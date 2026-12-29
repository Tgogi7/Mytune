package com.opentune.data.together

import com.opentune.data.innertube.Innertube
import com.opentune.data.innertube.InnertubeParser
import com.opentune.data.model.SearchFilter
import com.opentune.data.model.Song
import com.opentune.i18n.Tr
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * DJ Nep, the room's DJ without any AI: it looks songs up in the catalogue
 * the app already searches (YouTube Music), keeps to what the room has
 * played and queued, and says what it did in a line or two. It costs
 * nothing, needs no key and no account, and works the same on the phone and
 * on the computer, because it is the same code.
 *
 * What it can't do is anything that needs judgment: it doesn't understand a
 * mood it can't search for, and it picks by what the search returns, in
 * order. The plan (Plan-DJ-IA) puts an optional AI in front of this later;
 * this is the floor that always works.
 *
 * The room hands it its hooks: what has been played, what to add (the
 * session's own add, which labels the songs "DJ Nep"), how to speak.
 */
internal class DjNep(
    /** Everything the room has played or queued, by id, so nothing is repeated. */
    private val known: () -> Set<String>,
    /** The last songs the room played, newest first: what fills the queue when it runs dry is seeded from them. */
    private val recent: () -> List<Song>,
    private val add: (List<Song>) -> Unit,
    private val say: (String) -> Unit,
    /** A line for [to] alone, with the numbered options it may pick from. */
    private val ask: (to: String, text: String, options: List<String>) -> Unit,
    /** The catalogue's songs for a text: YouTube Music's, unless a test hands in its own. */
    private val lookup: (suspend (text: String, limit: Int) -> List<Song>)? = null,
    /** What plays after a song: its radio, unless a test hands in its own. */
    private val after: (suspend (videoId: String, limit: Int) -> List<Song>)? = null,
) : DjBrain {

    /** Songs offered to someone and not yet chosen, by member: the answer "/song 2" picks from here. */
    private val offered = HashMap<String, List<Song>>()

    override suspend fun ask(from: String, name: String, request: Msg.DjRequest) {
        when (request.action) {
            "queue" -> queue(from, name, request.text, request.count)
            "song" -> song(from, name, request.text)
            "fill" -> fill(request.count)
        }
    }

    /** `/cola 10 reggaeton para bailar`: as many songs as the search for it gives, filled out with the radio of the best one. */
    private suspend fun queue(from: String, name: String, text: String, count: Int) {
        val picked = pick(text, count)
        if (picked.isEmpty()) {
            ask(from, Tr.f("Nothing in the catalogue answers to \"{0}\". Try naming an artist or a genre.", text), emptyList())
            return
        }
        add(picked)
        say(pickLine(name, text, picked))
    }

    /** `/cancion …`: one song. A clear match goes straight in; a doubtful one is offered back as numbered options. */
    private suspend fun song(from: String, name: String, text: String) {
        val n = text.toIntOrNull()
        val waiting = offered[from]
        if (n != null && waiting != null) {
            offered.remove(from)
            val chosen = waiting.getOrNull(n - 1)
            if (chosen == null) { ask(from, Tr.t("That number isn't among the ones I offered."), emptyList()); return }
            add(listOf(chosen))
            say(Tr.f("For {0}: \"{1}\" by {2}, next in the queue.", name, chosen.title, chosen.artist))
            return
        }
        val found = (lookup ?: ::search)(text, 8)
        if (found.isEmpty()) {
            ask(from, Tr.f("Nothing in the catalogue answers to \"{0}\".", text), emptyList())
            return
        }
        val words = words(text)
        val sure = found.firstOrNull { s -> words(s.title).let { t -> t.isNotEmpty() && t.all { it in words } } }
        if (sure != null) {
            add(listOf(sure))
            say(Tr.f("For {0}: \"{1}\" by {2}, next in the queue.", name, sure.title, sure.artist))
        } else {
            val options = found.take(3)
            offered[from] = options
            ask(
                from,
                Tr.t("I have a few that could be it. Answer /cancion and the number:"),
                options.mapIndexed { i, s -> "${i + 1}. ${s.title} — ${s.artist}" },
            )
        }
    }

    /** The queue was running dry: songs from the radio of what played last, or from the room's own taste when nothing has played. */
    private suspend fun fill(count: Int) {
        val seed = recent().firstOrNull { it.videoId.isNotBlank() }
        val songs = seed?.let { (after ?: ::radio)(it.videoId, 40) }.orEmpty().filter { it.videoId !in known() }
        if (songs.isEmpty()) return
        val picked = spread(songs).take(count)
        add(picked)
        say(if (seed != null) Tr.f("The queue was running short — {0} more, going by \"{1}\".", picked.size, seed.title) else Tr.f("The queue was running short — {0} more.", picked.size))
    }

    /** Up to [count] songs for [text]: the search's own answers first, then the radio of the best of them. */
    private suspend fun pick(text: String, count: Int): List<Song> {
        val own = (lookup ?: ::search)(text, 40)
        val first = own.firstOrNull()
        val extra = if (own.size < count && first != null) (after ?: ::radio)(first.videoId, 40) else emptyList()
        val pool = (own + extra).filter { it.videoId !in known() && !it.isVideo }
        return spread(distinct(pool)).take(count)
    }

    private fun distinct(songs: List<Song>): List<Song> {
        val seen = HashSet<String>()
        return songs.filter { seen.add(it.videoId) }
    }

    /** Songs with no two of the same artist in a row, so a queue reads like one, not like an album. */
    private fun spread(songs: List<Song>): List<Song> {
        val out = ArrayList<Song>()
        val rest = songs.toMutableList()
        while (rest.isNotEmpty()) {
            val next = rest.indexOfFirst { it.artist != out.lastOrNull()?.artist }.let { if (it < 0) 0 else it }
            out += rest.removeAt(next)
        }
        return out
    }

    /** The catalogue's songs for [text], best first. A search that fails is a search with no answer. */
    private suspend fun search(text: String, limit: Int): List<Song> = withContext(Dispatchers.IO) {
        runCatching {
            InnertubeParser.parseSearchSongs(Innertube.search(text, SearchFilter.SONGS.params)).take(limit)
        }.getOrNull().orEmpty()
    }

    /** What YouTube Music plays after [videoId]: its radio. The seed itself comes first and is left out. */
    private suspend fun radio(videoId: String, limit: Int): List<Song> = withContext(Dispatchers.IO) {
        runCatching {
            InnertubeParser.parseWatchQueue(Innertube.next(videoId), songsOnly = true).drop(1).take(limit)
        }.getOrNull().orEmpty()
    }

    private fun pickLine(name: String, text: String, picked: List<Song>): String {
        val artists = picked.map { it.artist }.distinct().take(4)
        val more = if (picked.map { it.artist }.distinct().size > 4) "…" else ""
        return Tr.f("For {0}: {1} songs of \"{2}\" — {3}{4}. They go after what people asked for.", name, picked.size, text, artists.joinToString(", "), more)
    }

    /** A title's words, lower-cased, without punctuation: what a search's words are compared with. */
    private fun words(s: String): Set<String> = s.lowercase().split(Regex("[^\\p{L}\\p{N}']+")).filter { it.length > 1 }.toSet()
}
