package com.opentune.data.together

import com.opentune.data.Http
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request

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

    /** giphy.com/gifs/some-name-ID or giphy.com/gifs/ID: the ID is the picture's own name at media.giphy.com. */
    private fun giphy(url: String): String? {
        val id = url.substringBefore('?').trimEnd('/').substringAfterLast('/').substringAfterLast('-')
        return id.takeIf { it.length >= 6 && it.all { c -> c.isLetterOrDigit() } }?.let { "https://media.giphy.com/media/$it/giphy.gif" }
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
