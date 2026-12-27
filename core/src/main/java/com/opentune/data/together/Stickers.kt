package com.opentune.data.together

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.DocumentsContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The phone's sticker pack for the room's chat. Stickers come from wherever
 * the user has them — a sticker maker app's files, something saved from
 * WhatsApp, a picture of their own — and go out with the message itself, so
 * no server ever holds them: a sticker is small (a few KB) and a message is
 * sealed, which is more private than any of the big sticker services.
 *
 * Anything imported is made small enough to travel inside a message (see
 * [MAX_BYTES]), except a moving one too heavy for that: its frames are its
 * bytes and can't be squeezed, so it's kept whole (see [MAX_PACK]) and sent
 * by link instead (see [GifLinks.upload]), whole and moving.
 */
object Stickers {

    /**
     * The most a sticker may weigh as it travels: with encoding and sealing,
     * still comfortably within a relay's event limit.
     */
    const val MAX_BYTES = 24 * 1024

    /**
     * The most a MOVING sticker (a GIF, an animated WebP) may weigh. A still
     * one can always be squeezed smaller — a moving one can't, its frames are
     * its bytes, so it gets the extra room a message can still carry: sealed
     * and encoded it stays under the ~64KB most public relays take.
     */
    const val MAX_ANIMATED = 32 * 1024

    /**
     * The most a moving sticker may weigh ON THIS PHONE. The pack keeps a
     * heavy one's own bytes — it can still be sent whole, by link (see
     * [GifLinks.upload]) — and only what nothing can do with is squeezed:
     * stills, and whatever is heavier than even a link is worth.
     */
    const val MAX_PACK = 6 * 1024 * 1024

    /** A sticker in the pack, named by the file that holds it. */
    class Sticker(val id: String, val addedAt: Long) {
        internal val file: File? get() = dir?.resolve("$id.img")
    }

    private var dir: File? = null
    private val _stickers = MutableStateFlow<List<Sticker>>(emptyList())
    val stickers: StateFlow<List<Sticker>> = _stickers.asStateFlow()

    /** What a folder import takes for a picture, by its own ending. */
    private val IMPORT_TYPES = setOf("webp", "gif", "png", "jpg", "jpeg")

    fun init(context: Context) {
        dir = context.getDir("together_stickers", Context.MODE_PRIVATE)
        reload()
    }

    private fun reload() {
        val d = dir ?: return
        _stickers.value = d.listFiles()?.filter { it.isFile }
            ?.map { Sticker(it.nameWithoutExtension, it.lastModified()) }
            ?.sortedBy { it.addedAt } ?: emptyList()
    }

    /** The sticker [id]'s bytes as sent; null when it's gone or too heavy to send. */
    suspend fun bytes(id: String): ByteArray? = withContext(Dispatchers.IO) {
        dir?.resolve("$id.img")?.takeIf { it.isFile && it.length() in 1..MAX_PACK }?.readBytes()
    }

    /**
     * What [bytes] already in the pack look like, so the same sticker doesn't
     * go in twice: its size and its first bytes, hashed together — fast to
     * take even from a heavy original, and different for anything different.
     */
    private fun fingerprint(bytes: ByteArray): String {
        val head = bytes.copyOf(minOf(16 * 1024, bytes.size))
        val md = java.security.MessageDigest.getInstance("MD5")
        md.update(bytes.size.toString().toByteArray())
        md.update(head)
        return md.digest().joinToString("") { "%02x".format(it) }
    }

    /** The pack's own stickers' fingerprints (see [fingerprint]); what's already had. */
    private suspend fun fingerprints(): HashSet<String> = withContext(Dispatchers.IO) {
        val out = HashSet<String>()
        val files = dir?.listFiles() ?: return@withContext out
        for (f in files) {
            if (out.size >= 400) break
            if (!f.isFile || f.length() !in 1..MAX_PACK) continue
            runCatching {
                java.io.RandomAccessFile(f, "r").use { raf ->
                    val head = ByteArray(minOf(16 * 1024, f.length().toInt()))
                    raf.readFully(head)
                    val md = java.security.MessageDigest.getInstance("MD5")
                    md.update(f.length().toString().toByteArray())
                    md.update(head)
                    out.add(md.digest().joinToString("") { "%02x".format(it) })
                }
            }
        }
        out
    }

    /** The bytes a message's sticker carries ([data] as sent); null when they aren't a sticker's. */
    fun sent(data: String?): ByteArray? =
        data?.let { runCatching { java.util.Base64.getDecoder().decode(it) }.getOrNull() }
            ?.takeIf { it.size in 1..MAX_BYTES || (it.size in 1..MAX_ANIMATED && moves(it)) }

    /**
     * Adds the images at [uris] to the pack: picked from files (what sticker
     * apps export) or shared by one. Each that can be made small enough goes
     * in; how many did.
     */
    suspend fun import(context: Context, uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        val d = dir ?: return@withContext 0
        val have = fingerprints()
        var added = 0
        var had = 0
        var unreadable = 0
        var over = 0
        for (uri in uris) {
            // Generous with what comes in: a big sticker just needs more squeezing.
            val raw = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
            if (raw == null || raw.isEmpty()) { unreadable++; continue }
            if (raw.size > MAX_PACK) { over++; continue }
            // A moving one keeps its own bytes: heavy as it is, it can still go
            // out whole by link (see [GifLinks.upload]). Anything else is
            // squeezed into what travels inside a message. A sticker the pack
            // already has — the same folder brought in twice — goes in once.
            val keep = if (moves(raw) && raw.size <= MAX_PACK) raw else prepared(raw)
            if (keep == null) { unreadable++; continue }
            val fp = fingerprint(keep)
            if (fp in have) { had++; continue }
            have.add(fp)
            val out = File(d, "${System.currentTimeMillis()}-${(100..999).random()}.img")
            out.writeBytes(keep)
            added++
        }
        if (added > 0) reload()
        // Said down so a pick that came up short can be read back: whose it
        // was, what the pack already had, what couldn't be read at all, and
        // what the whole pack came to.
        JamLog.event("import", "${uris.size} picked: $added added, $had already in the pack, $unreadable unreadable, $over over ${MAX_PACK / 1024 / 1024}MB — the pack now holds ${_stickers.value.size}")
        added
    }

    /**
     * Adds every image inside the folder at [path], read straight off the
     * storage: the way in when the system's folder picker can't reach it —
     * MIUI's own file manager won't pick folders at all. The folders inside
     * count too (WhatsApp's stickers live in a folder per pack, one level
     * down), and what the pack already has stays out. How many went in.
     */
    suspend fun importFolder(context: Context, path: String): Int = withContext(Dispatchers.IO) {
        val d = dir ?: return@withContext 0
        val folder = File(path.trim().removePrefix("file://").removeSuffix("/"))
        if (!folder.isDirectory) {
            JamLog.event("import", "not a folder: $path")
            return@withContext 0
        }
        val have = fingerprints()
        var added = 0
        var found = 0
        var folders = 0
        var had = 0
        var unreadable = 0
        var over = 0
        // The folder itself and a few levels inside it, however many packs
        // deep they sit; the walked count keeps a fat folder from running away.
        for (f in folder.walkTopDown().take(4_000)) {
            if (added >= 200) break
            if (f.isDirectory) { folders++; continue }
            if (f.length() !in 1..MAX_PACK || f.extension.lowercase() !in IMPORT_TYPES) continue
            found++
            val raw = runCatching { f.readBytes() }.getOrNull()
            if (raw == null || raw.isEmpty()) { unreadable++; continue }
            if (raw.size > MAX_PACK) { over++; continue }
            val keep = if (moves(raw) && raw.size <= MAX_PACK) raw else prepared(raw)
            if (keep == null) { unreadable++; continue }
            val fp = fingerprint(keep)
            if (fp in have) { had++; continue }
            have.add(fp)
            File(d, "${System.currentTimeMillis()}-${(100..999).random()}.img").writeBytes(keep)
            added++
        }
        if (added > 0) reload()
        // The walk, what it found, and what the pack made of it: read back
        // when a whole folder comes up short. Stopping at 200 is by design —
        // bringing the folder again takes the next batch of it.
        JamLog.event(
            "import",
            "folder: $folders folders walked, $found pictures, $added added" +
                (if (added >= 200) " (stopped at 200 — bring it again for the next batch)" else "") +
                ", $had already in the pack, $unreadable unreadable, $over over ${MAX_PACK / 1024 / 1024}MB — the pack now holds ${_stickers.value.size}",
        )
        added
    }

    /**
     * WhatsApp's own sticker folder, when it's there to be read. On Android 11
     * and later the storage's `Android/media` corner is every app's to see,
     * which is where WhatsApp keeps the stickers it saves.
     */
    fun whatsappFolder(): File? {
        val roots = listOf(
            android.os.Environment.getExternalStorageDirectory(),
            File("/storage/emulated/0"),
        ).distinct()
        // WhatsApp moved its Media folder under its own name in newer
        // versions — both layouts are looked in, for both its apps.
        val paths = listOf(
            "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Stickers",
            "Android/media/com.whatsapp.w4b/WhatsApp/Media/WhatsApp Stickers",
            "Android/media/com.whatsapp/WhatsApp Media/WhatsApp Stickers",
            "Android/media/com.whatsapp.w4b/WhatsApp Media/WhatsApp Stickers",
            "WhatsApp/Media/WhatsApp Stickers",
        )
        val found = roots.firstNotNullOfOrNull { root -> paths.firstNotNullOfOrNull { p -> File(root, p).takeIf { it.isDirectory } } }
        JamLog.event(
            "import",
            if (found != null) "WhatsApp stickers folder: ${found.absolutePath}" else "no WhatsApp sticker folder on this phone (looked in ${roots.size} roots × ${paths.size} layouts)",
        )
        return found
    }

    /**
     * Adds every image inside the folder at [tree]: a sticker app's folder on
     * its own, or WhatsApp's sticker folder (`Android/media/com.whatsapp/…`),
     * or anywhere a folder picker can reach — sticker packs don't offer
     * themselves for download, but they're all files inside somewhere.
     * How many went in.
     */
    suspend fun importTree(context: Context, tree: Uri): Int = withContext(Dispatchers.IO) {
        val kids = mutableListOf<Uri>()
        // The tree's own documents, and its folders' (sticker packs sit one
        // deep inside their folder): walked level by level, a few deep,
        // collecting every image on the way.
        var level = listOf(DocumentsContract.getTreeDocumentId(tree))
        repeat(4) {
            if (kids.size >= 200) return@repeat
            val next = mutableListOf<String>()
            for (doc in level) {
                if (kids.size >= 200) break
                val children = runCatching {
                    DocumentsContract.buildChildDocumentsUriUsingTree(tree, doc)
                }.getOrNull() ?: continue
                runCatching {
                    context.contentResolver.query(
                        children,
                        arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_MIME_TYPE),
                        null, null, null,
                    )?.use { c ->
                        while (c.moveToNext() && kids.size < 200) {
                            val id = c.getString(0) ?: continue
                            val mime = c.getString(1) ?: continue
                            if (mime == DocumentsContract.Document.MIME_TYPE_DIR) next.add(id)
                            else if (mime.startsWith("image/")) kids.add(DocumentsContract.buildDocumentUriUsingTree(children, id))
                        }
                    }
                }
            }
            level = next
        }
        // The tree's own walk, said before the import's own say: a folder
        // picker that offered nothing is read as that, not as "nothing added".
        JamLog.event("import", "a picked folder offered ${kids.size} pictures")
        if (kids.isEmpty()) 0 else import(context, kids)
    }

    /**
     * What [raw] becomes in a message: itself when it fits (a moving one up
     * to [MAX_ANIMATED], so it still moves; anything else up to
     * [MAX_BYTES]), and anything else squeezed until it does. Null when it
     * can't be read at all — what a keyboard hands over and what a file
     * import reads both pass through here, so everything goes out the same
     * small way.
     */
    fun prepared(raw: ByteArray): ByteArray? =
        if ((moves(raw) && raw.size <= MAX_ANIMATED) || (raw.size <= MAX_BYTES && !moves(raw))) raw else squeezed(raw)

    /** Whether [raw] is a GIF or an animated WebP, so its bytes can go untouched (see [prepared]). */
    fun animated(raw: ByteArray): Boolean = moves(raw)

    fun remove(sticker: Sticker) {
        sticker.file?.delete()
        reload()
    }

    /** A GIF or an animated WebP, which keeps moving only if its bytes go untouched. */
    private fun moves(b: ByteArray): Boolean = when {
        b.size > 20 && String(b, 0, 6, Charsets.US_ASCII) == "GIF89a" -> true
        b.size > 21 && String(b, 0, 4, Charsets.US_ASCII) == "RIFF" && String(b, 8, 4, Charsets.US_ASCII) == "WEBP" && b[20].toInt() and 0x02 != 0 -> true
        else -> false
    }

    /** [raw] as a WebP no bigger than [MAX_BYTES], halving the size until it fits; null when it can't be read at all. */
    private fun squeezed(raw: ByteArray, side: Int = 320): ByteArray? {
        val bitmap = BitmapFactory.decodeByteArray(raw, 0, raw.size) ?: return null
        fun write(max: Int, format: Bitmap.CompressFormat): ByteArray? {
            val scaled = if (bitmap.width <= max && bitmap.height <= max) bitmap else
                Bitmap.createScaledBitmap(bitmap, (bitmap.width * max / maxOf(bitmap.width, bitmap.height)).coerceAtLeast(1),
                    (bitmap.height * max / maxOf(bitmap.width, bitmap.height)).coerceAtLeast(1), true)
            for (quality in intArrayOf(90, 75, 60, 45)) {
                val out = java.io.ByteArrayOutputStream()
                @Suppress("DEPRECATION") // WEBP with a quality is WebP lossy everywhere this runs.
                if (scaled.compress(format, quality, out) && out.size() in 1..MAX_BYTES) return out.toByteArray()
            }
            return null
        }
        var out = write(side, Bitmap.CompressFormat.WEBP)
        if (out == null && side > 128) out = write(side / 2, Bitmap.CompressFormat.WEBP)
        if (out == null) out = write(128, Bitmap.CompressFormat.PNG)
        return out
    }
}
