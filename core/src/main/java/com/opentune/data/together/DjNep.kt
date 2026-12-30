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
 * An ask can say what it means (see [parseAsk]): @@ the artists, @ the
 * genre, # anything else, and the free words are a song's name or a piece
 * of its lyric or a mood. A queue starts with the best match for the words
 * and goes on with what plays along with it — not with ten songs whose
 * titles all carry the same words.
 *
 * What it can't do is anything that needs judgment: it doesn't understand a
 * mood it can't search for, and it picks by what the search returns, in
 * order. The plan (Plan-DJ-IA) puts an optional AI in front of this later;
 * this is the floor that always works.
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

    /** `/cola 10 …`: the best match for the words first, then what plays along with it. */
    private suspend fun queue(from: String, name: String, text: String, count: Int) {
        val askWhat = parseAsk(text)
        val picked = when (askWhat.mode) {
            "random" -> random(count)
            "like" -> likeThis(count)
            else -> goingBy(askWhat, count)
        }
        if (picked.isEmpty()) {
            this.ask(from, Tr.f("Nothing in the catalogue answers to \"{0}\". Try naming an artist or a genre.", text), emptyList())
            return
        }
        add(picked)
        say(lineFor(name, askWhat, picked))
    }

    /**
     * A queue going by an ask's own words: the best match for them first — the song itself,
     * when the words name one — and then what plays along with it: the same artists when the
     * ask named them, and the radio of what matched. Not ten songs whose titles all carry the
     * ask's words, which is what a plain search of the whole ask gives.
     */
    private suspend fun goingBy(askWhat: DjAsk, count: Int): List<Song> {
        val search = listOf(askWhat.what, askWhat.artists.joinToString(" "), askWhat.genre, askWhat.extra)
            .filter { it.isNotBlank() }.joinToString(" ")
        val own = (lookup ?: ::search)(search, 40).filter { it.videoId !in known() && !it.isVideo }
        val first = when {
            own.isEmpty() -> null
            // The ask named a song (and maybe its artists): the match is one whose title
            // carries the ask's own words, by the artists asked for when there were any.
            askWhat.what.isNotBlank() -> own.firstOrNull { matches(it, askWhat) } ?: own.first()
            else -> own.first()
        } ?: return emptyList()
        // What plays along with it: the same artists when named, then the radio of the match.
        val more = ArrayList<Song>()
        if (askWhat.artists.isNotEmpty()) {
            val named = askWhat.artists.joinToString(" ")
            more += (lookup ?: ::search)(named, 40).filter { it.videoId !in known() && !it.isVideo && it.videoId != first.videoId }
        }
        more += (after ?: ::radio)(first.videoId, 40)
        more += own.filter { it.videoId != first.videoId }
        val picked = ArrayList<Song>()
        picked += first
        for (s in spread(distinct(more))) { if (picked.size >= count) break; if (s.videoId !in known() && s.videoId !in picked.map { it.videoId }) picked += s }
        return picked
    }

    /** `/cola … como esta`: what plays after what's playing now. */
    private suspend fun likeThis(count: Int): List<Song> {
        val seed = recent().firstOrNull { it.videoId.isNotBlank() } ?: return random(count)
        val songs = (after ?: ::radio)(seed.videoId, 40).filter { it.videoId !in known() }
        if (songs.isEmpty()) return emptyList()
        return spread(songs).take(count)
    }

    /** `/cola … azar`: the DJ's own pick, from the radio of a song the room played. */
    private suspend fun random(count: Int): List<Song> {
        val played = recent().filter { it.videoId.isNotBlank() }
        val seed = played.randomOrNull() ?: return emptyList()
        val songs = (after ?: ::radio)(seed.videoId, 40).filter { it.videoId !in known() }
        if (songs.isEmpty()) return emptyList()
        return songs.shuffled().take(count)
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
        val askWhat = parseAsk(text)
        val search = listOf(askWhat.what, askWhat.artists.joinToString(" ")).filter { it.isNotBlank() }.joinToString(" ")
        val found = (lookup ?: ::search)(search, 8)
        if (found.isEmpty()) {
            ask(from, Tr.f("Nothing in the catalogue answers to \"{0}\".", text), emptyList())
            return
        }
        val sure = found.firstOrNull { matches(it, askWhat) }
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

    /** Whether [s] is what the ask means: its title carries the ask's free words, and its artists carry the artists asked for. */
    private fun matches(s: Song, askWhat: DjAsk): Boolean {
        val want = words(askWhat.what)
        if (want.isNotEmpty() && !words(s.title).let { t -> t.isNotEmpty() && want.all { it in t } }) return false
        val wantArtists = askWhat.artists.flatMap { words(it) }
        if (wantArtists.isNotEmpty()) {
            val have = words(s.artist + " " + s.title)
            if (!wantArtists.all { it in have }) return false
        }
        return true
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

    /** What the DJ says it did with a queue, so the room knows what it's getting. */
    private fun lineFor(name: String, askWhat: DjAsk, picked: List<Song>): String {
        val artists = picked.map { it.artist }.distinct().take(4)
        val more = if (picked.map { it.artist }.distinct().size > 4) "…" else ""
        return when {
            askWhat.mode == "random" -> Tr.f("For {0}: {1} of the DJ's own pick — {2}{3}.", name, picked.size, artists.joinToString(", "), more)
            askWhat.mode == "like" -> Tr.f("For {0}: {1} like what's playing — {2}{3}.", name, picked.size, artists.joinToString(", "), more)
            askWhat.artists.isNotEmpty() -> Tr.f("For {0}: {1} going by \"{2}\" — {3}{4}, and what plays along with it.", name, picked.size, askWhat.artists.joinToString(", "), artists.joinToString(", "), more)
            else -> Tr.f("For {0}: {1} going by \"{2}\" — {3}{4}, and what plays along with it.", name, picked.size, askWhat.what, artists.joinToString(", "), more)
        }
    }

    /** A title's words, lower-cased, without punctuation: what a search's words are compared with. */
    private fun words(s: String): Set<String> = s.lowercase().split(Regex("[^\\p{L}\\p{N}']+")).filter { it.length > 1 }.toSet()
}
