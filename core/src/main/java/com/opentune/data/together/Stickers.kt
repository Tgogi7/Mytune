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
 * Anything imported is made small enough to send ([MAX_BYTES]): one that
 * already moves (a GIF, an animated WebP) and fits goes as it is, so it still
 * moves on the other phones; anything else is resized and squeezed as WebP.
 */
object Stickers {

    /** The most a sticker may weigh as it travels: with encoding and sealing, still comfortably within a relay's event limit. */
    const val MAX_BYTES = 24 * 1024

    /** A sticker in the pack, named by the file that holds it. */
    class Sticker(val id: String, val addedAt: Long) {
        internal val file: File? get() = dir?.resolve("$id.img")
    }

    private var dir: File? = null
    private val _stickers = MutableStateFlow<List<Sticker>>(emptyList())
    val stickers: StateFlow<List<Sticker>> = _stickers.asStateFlow()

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
        dir?.resolve("$id.img")?.takeIf { it.isFile && it.length() in 1..MAX_BYTES }?.readBytes()
    }

    /** The bytes a message's sticker carries ([data] as sent); null when they aren't a sticker's. */
    fun sent(data: String?): ByteArray? =
        data?.let { runCatching { java.util.Base64.getDecoder().decode(it) }.getOrNull() }?.takeIf { it.size in 1..MAX_BYTES }

    /**
     * Adds the images at [uris] to the pack: picked from files (what sticker
     * apps export) or shared by one. Each that can be made small enough goes
     * in; how many did.
     */
    suspend fun import(context: Context, uris: List<Uri>): Int = withContext(Dispatchers.IO) {
        val d = dir ?: return@withContext 0
        var added = 0
        for (uri in uris) {
            // Generous with what comes in: a big sticker just needs more squeezing.
            val raw = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull() ?: continue
            if (raw.isEmpty() || raw.size > 8 * MAX_BYTES) continue
            val keep = prepared(raw) ?: continue
            val out = File(d, "${System.currentTimeMillis()}-${(100..999).random()}.img")
            out.writeBytes(keep)
            added++
        }
        if (added > 0) reload()
        added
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
        val children = runCatching {
            DocumentsContract.buildChildDocumentsUriUsingTree(tree, DocumentsContract.getTreeDocumentId(tree))
        }.getOrNull()
        if (children != null) runCatching {
            context.contentResolver.query(
                children,
                arrayOf(DocumentsContract.Document.COLUMN_DOCUMENT_ID, DocumentsContract.Document.COLUMN_MIME_TYPE),
                null, null, null,
            )?.use { c ->
                while (c.moveToNext() && kids.size < 200) {
                    if (c.getString(1)?.startsWith("image/") == true) {
                        kids.add(DocumentsContract.buildDocumentUriUsingTree(children, c.getString(0)))
                    }
                }
            }
        }
        if (kids.isEmpty()) 0 else import(context, kids)
    }

    /**
     * What [raw] becomes in a message: itself when it fits and moves, and
     * anything else squeezed until it does. Null when it can't be read at
     * all — what a keyboard hands over and what a file import reads both
     * pass through here, so everything goes out the same small way.
     */
    fun prepared(raw: ByteArray): ByteArray? =
        if (raw.size <= MAX_BYTES && moves(raw)) raw else squeezed(raw)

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
