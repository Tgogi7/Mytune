package com.opentune.data.together

import com.opentune.data.Http
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody

/**
 * The link someone shares from their browser is almost never the GIF: it's
 * Tenor's or Giphy's page around it, and a page doesn't move. This turns a
 * shared link into the address of the GIF itself, which is what a message
 * carries and every phone fetches on its own.
 *
 * Without API keys — the free ones are gone — the page is simply read and
 * its own picture found in it, the same way a browser embeds it.
 */
object GifLinks {

    /** The GIF [url] points at: [url] itself when it already is one, the one its page carries, or null when there's no telling. */
    suspend fun resolve(url: String): String? = withContext(Dispatchers.IO) {
        val u = url.trim()
        if (!u.startsWith("http://") && !u.startsWith("https://")) null
        else {
            val bare = u.substringBefore('?')
            // A media address is its own answer, whatever site served it.
            if (bare.endsWith(".gif") || bare.endsWith(".webp")) u
            else when (hostOf(u)) {
                "giphy.com", "www.giphy.com" -> giphy(u)
                else -> if ("tenor.com" in hostOf(u)) tenor(u) else og(u)
            }
        }
    }

    /** The site of [url], lower-case, or "" when it doesn't look like an address. */
    private fun hostOf(url: String): String {
        val at = url.indexOf("://")
        val rest = if (at >= 0) url.substring(at + 3) else url
        return rest.substringBefore('/').substringBefore(':').lowercase()
    }

    /**
     * GIFs about [query] — one page of them (see [searchPage]), or the search
     * has nothing to say.
     */
    suspend fun search(query: String, limit: Int = 40): List<String> =
        searchPage(query, null, limit)?.gifs ?: emptyList()

    /**
     * One page of a GIF search, and where the next one is: the same search
     * Tenor's own site runs in every browser — its public web API, no
     * account, no sign-up, nothing to expire. [pos] is the last page's
     * [GifPage.next], or null for the first; each page carries forty, the
     * search going on for as long as it has more.
     */
    suspend fun searchPage(query: String, pos: String?, limit: Int = 40): GifPage? = withContext(Dispatchers.IO) {
        val q = query.trim()
        if (q.isEmpty()) return@withContext null
        val url = "https://tenor.googleapis.com/v2/search" +
            "?q=" + java.net.URLEncoder.encode(q, "UTF-8") +
            "&key=AIzaSyCZt6SSh5VgVPzD9fhyzG1DprdPRhtoaR4&client_key=tenor_web" +
            // Both the full GIF and Tenor's middle size are asked for; the middle one
            // is what a message carries (see [pick]): the same picture at 360px,
            // a third of the weight, and so a third of the wait on every phone.
            "&limit=$limit&media_filter=gif,mediumgif&contentfilter=medium" +
            (pos?.let { "&pos=" + java.net.URLEncoder.encode(it, "UTF-8") } ?: "")
        val body = fetch(url) ?: run {
            JamLog.event("gif", "Tenor wouldn't answer for \"$q\"")
            return@withContext null
        }
        val root = runCatching { Json.parseToJsonElement(body).jsonObject }.getOrNull() ?: run {
            JamLog.event("gif", "Tenor answered something else for \"$q\"")
            return@withContext null
        }
        // Each result's own GIF, in the order Tenor ranks them; each is named
        // once, so a page never carries a picture twice.
        val gifs = root["results"]?.jsonArray?.mapNotNull { result ->
            runCatching {
                val formats = result.jsonObject["media_formats"]?.jsonObject
                listOf("mediumgif", "gif").firstNotNullOfOrNull { name -> formats?.get(name)?.jsonObject?.get("url")?.jsonPrimitive?.content }
            }.getOrNull()
        }?.distinct()?.take(limit) ?: emptyList()
        val next = root["next"]?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }
        JamLog.event("gif", "Tenor had ${gifs.size} for \"$q\"${if (next == null) ", the last of it" else ""}")
        GifPage(gifs, next)
    }

    /**
     * A page of a GIF search: the addresses ready to send, and where the
     * page after this one is — its own token, handed to [searchPage] as its
     * pos. No next means the search is done.
     */
    data class GifPage(val gifs: List<String>, val next: String?)

    /** giphy.com/gifs/some-name-ID or giphy.com/gifs/ID: the ID is the picture's own name at media.giphy.com. */
    private fun giphy(url: String): String? {
        val id = url.substringBefore('?').trimEnd('/').substringAfterLast('/').substringAfterLast('-')
        return id.takeIf { it.length >= 6 && it.all { c -> c.isLetterOrDigit() } }?.let { "https://media.giphy.com/media/$it/giphy.gif" }
    }

    /**
     * A sticker or a GIF too heavy for a message (see [Stickers.MAX_ANIMATED])
     * needs somewhere to live: sent by link instead, it goes whole and moving,
     * the way the GIFs tab sends its own. This puts [bytes] on a host that's
     * free and needs no account — catbox.moe first, which also keeps what it
     * takes for good; when it won't answer (a network that won't reach it, a
     * bad day), two more take their turn — and hands back the address for a
     * message to carry.
     *
     * The same picture going out again doesn't get a new home: the last few
     * hundred uploads are remembered by what they were. The address is
     * unguessable and travels sealed inside the message, but the picture
     * itself sits on a public host: anyone with the address could see it,
     * the same trade a Tenor GIF's link already makes. When no host will
     * take it, null comes back, and the caller falls back to sending what
     * fits.
     */
    suspend fun upload(bytes: ByteArray, ext: String): String? = withContext(Dispatchers.IO) {
        val key = java.security.MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        synchronized(hosted) { hosted[key] }?.let {
            JamLog.event("upload", "the same ${bytes.size / 1024}KB goes out again, already hosted")
            return@withContext it
        }
        // The house's own server, when one runs (see [setOwnHost]): tried
        // ahead of the public ones — the jam's pictures travel by its own
        // wire, where no rate limit and no stranger's day has a say.
        var url: String? = null
        val own = ownHost
        if (own != null) {
            url = posted(own, emptyList(), "file", "sticker.$ext", bytes)?.takeIf { it.startsWith("http") }
            JamLog.event("upload", if (url != null) "hosted ${bytes.size / 1024}KB on the house's own server" else "the house's own server wouldn't take ${bytes.size / 1024}KB")
        }
        // The host that took the last one goes first: a network that can't
        // reach one of these proves it once, slowly, and shouldn't have to
        // prove it again on every sticker.
        if (url == null) {
            val order = if (lastGood >= 0) listOf(lastGood) + hosts.indices.filter { it != lastGood } else hosts.indices.toList()
            for (i in order) {
                url = hosts[i](bytes, ext)
                if (url != null) { lastGood = i; break }
            }
        }
        if (url != null) {
            synchronized(hosted) { hosted[key] = url }
            // Said for the public hosts (the house's own say above); by name,
            // so a log read says which wire a picture took.
            val hostName = java.net.URI(url).host ?: "?"
            val ownName = own?.let { java.net.URI(it).host }
            if (ownName == null || hostName != ownName) JamLog.event("upload", "hosted ${bytes.size / 1024}KB on $hostName")
        } else {
            JamLog.event("upload", "no host would take ${bytes.size / 1024}KB")
        }
        url
    }

    /**
     * This house's own upload server, when one runs (see SERVIDOR-DEBIAN.md):
     * its address, set from the app's settings, kept for [upload] to try
     * first. It answers the way 0x0 and envs.sh do — a file in the "file"
     * field, the hosted address as the whole answer — so the tiny server on
     * the Debian is all it takes to move the jam's pictures home.
     */
    @Volatile var ownHost: String? = null

    /** Remembers [url] as the house's own host (see [ownHost]); null clears it. */
    fun setOwnHost(context: android.content.Context, url: String?) {
        val clean = url?.trim()?.takeIf { it.startsWith("http") }
        ownHost = clean
        context.getSharedPreferences("together", android.content.Context.MODE_PRIVATE)
            .edit().putString("file_host", clean).apply()
    }

    /** The house's own host as the settings left it, read once at the start. */
    fun loadOwnHost(context: android.content.Context) {
        ownHost = context.getSharedPreferences("together", android.content.Context.MODE_PRIVATE).getString("file_host", null)
    }

    /** Recent uploads, kept by what they were: a sticker sent twice is hosted once. */
    private val hosted = object : LinkedHashMap<String, String>(16, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, String>): Boolean = size > 300
    }

    /** The host that took the last upload (see [upload]), tried first next time. */
    @Volatile private var lastGood = -1

    /**
     * The hosts that take an anonymous upload, in order of trying. Which ones
     * a given network can reach is anybody's guess — envs.sh first, because
     * the picky networks usually let it through and the address it hands
     * back loads everywhere; [lastGood] tunes the rest.
     */
    private val hosts: List<(ByteArray, String) -> String?> = listOf(
        // Keeps them at least a month, usually much longer.
        { bytes, ext -> posted("https://envs.sh", emptyList(), "file", "sticker.$ext", bytes)?.takeIf { it.startsWith("https://") } },
        // Keeps files for good, up to 200MB each — on a short leash, because a
        // network that won't reach it usually won't say so, either.
        { bytes, ext ->
            posted(
                "https://catbox.moe/user/api.php",
                listOf("reqtype" to "fileupload"),
                "fileToUpload", "sticker.$ext", bytes,
                timeoutSeconds = 25,
            )?.takeIf { it.startsWith("https://") }
        },
        // The original of envs.sh, when its day is good.
        { bytes, ext -> posted("https://0x0.st", emptyList(), "file", "sticker.$ext", bytes)?.takeIf { it.startsWith("https://") } },
    )

    /**
     * [bytes] sent to [host] as a plain browser-style upload: the form parts
     * in [parts], the file in [field] named [name]. The host's whole answer,
     * or null when it wouldn't take it — said into the log when it didn't,
     * because "wouldn't" has as many reasons as networks.
     */
    private fun posted(
        host: String,
        parts: List<Pair<String, String>>,
        field: String,
        name: String,
        bytes: ByteArray,
        timeoutSeconds: Long = 60,
    ): String? =
        runCatching {
            val form = okhttp3.MultipartBody.Builder().setType(okhttp3.MultipartBody.FORM)
            parts.forEach { (k, v) -> form.addFormDataPart(k, v) }
            val body = form.addFormDataPart(field, name, bytes.toRequestBody("application/octet-stream".toMediaType())).build()
            val request = Request.Builder().url(host).post(body)
                .header("User-Agent", "Mozilla/5.0 (Android)").build()
            Http.client.newBuilder().callTimeout(timeoutSeconds, TimeUnit.SECONDS).build().newCall(request).execute().use { r ->
                if (r.isSuccessful) r.body?.string()?.trim()
                else {
                    JamLog.event("upload", "$host answered no: HTTP ${r.code}")
                    null
                }
            }
        }.getOrElse { e ->
            JamLog.event("upload", "$host couldn't be reached: ${e.javaClass.simpleName}")
            null
        }

    /** A tenor page: its own HTML carries the media link, in more than one place; the first is the one it shows. */
    private fun tenor(url: String): String? =
        mediaIn(fetch(url)) ?: og(url)?.let { if ("media.tenor.com" in hostOf(it)) it else null }

    /** Whatever page it is: what it says it embeds as its picture, when that picture moves. */
    private fun og(url: String): String? {
        val html = fetch(url) ?: return null
        return mediaIn(html) ?: meta(html, "og:image")?.takeIf { it.endsWith(".gif") || it.endsWith(".webp") }
            ?: meta(html, "og:video")?.takeIf { it.endsWith(".webm") || it.endsWith(".gif") }
    }

    /** The first media.tenor.com GIF in [html], which a tenor page always carries. */
    private fun mediaIn(html: String?): String? =
        html?.let { Regex("""https://media\.tenor\.com/[A-Za-z0-9_./-]+?\.(?:gif|webp)""").find(it)?.value }

    /** What a page's `<meta property="[prop]" content="…">` says, with either quoting around the value. */
    private fun meta(html: String, prop: String): String? {
        val hit = Regex("""<meta[^>]+property=["']$prop["'][^>]+content=["']([^"']+)["']""").find(html)?.groupValues?.get(1)
        return hit ?: Regex("""<meta[^>]+content=["']([^"']+?)["'][^>]+property=["']$prop["']""").find(html)?.groupValues?.get(1)
    }

    /** The page at [url], as text, kept small: it's read for a link or two, not kept. */
    private fun fetch(url: String): String? = runCatching {
        val client = Http.client.newBuilder().callTimeout(8, TimeUnit.SECONDS).build()
        client.newCall(Request.Builder().url(url).header("User-Agent", "Mozilla/5.0 (Android)").build()).execute().use { r ->
            if (!r.isSuccessful) return@runCatching null
            r.body?.byteStream()?.use { s ->
                s.readBytes().toString(Charsets.UTF_8).take(768 * 1024)
            }
        }
    }.getOrNull()
}
