package com.opentune.data.together

import com.opentune.i18n.Tr

/**
 * What the host lets the DJ do, as the room's settings say (see
 * [Msg.State.dj]). All off, or [on] off, and the DJ isn't there: no card,
 * no name in the chat, no command to ask anything of.
 */
@kotlinx.serialization.Serializable
data class DjSettings(
    /** The DJ is part of the room: it keeps the queue from running dry when asked to. */
    val on: Boolean = false,
    /** `/cola` — anyone may ask for a queue of songs to be added. */
    val queue: Boolean = true,
    /** `/cancion` — anyone may ask for one song, by name or by a piece of its lyrics. */
    val song: Boolean = true,
    /** The queue keeps itself full: when a song or less is left, the DJ puts more in, going by what played last. */
    val fill: Boolean = true,
)

/**
 * The chat's commands, as the room understands them: a message that begins
 * with `/` or `@` (at the very start — in the middle of a text it's just a
 * character) is read as one. A command that is real is handled here or sent
 * to the host for the DJ and is seen by no one else; one that isn't is no
 * command at all, and goes to the room as the plain text it is ("/hola" is
 * a greeting, not a command).
 *
 * Both the Spanish and the English name of each command are known: the room
 * speaks whichever its people do.
 */
object DjCommands {
    /** What a message that looked like a command turned out to be. */
    sealed interface Parsed {
        /** Shown on this phone alone: the list of what can be asked, or why nothing can. */
        data class Local(val lines: List<String>) : Parsed
        /** A request for the DJ, sent to the host only. [action] is "queue" or "song". */
        data class Request(val action: String, val text: String, val count: Int) : Parsed
        /** Not a command: the message goes to the room as it was written. */
        data object Plain : Parsed
    }

    /** The commands a guest may use with the room's settings [dj]. */
    fun enabled(dj: DjSettings?): List<Pair<String, String>> {
        if (dj == null || !dj.on) return emptyList()
        return buildList {
            if (dj.queue) add("/cola <n> <estilo, artistas, ánimo…>" to Tr.t("asks the DJ for a queue of songs"))
            if (dj.song) add("/cancion <nombre o un pedazo de la letra>" to Tr.t("asks the DJ for one song, which it confirms before playing"))
        }
    }

    /** Whether [text] starts like a command (see the class note): the chat shows the list then. */
    fun looksLikeCommand(text: String): Boolean {
        val t = text.trimStart()
        return (t.startsWith("/") || t.startsWith("@")) && t.length > 1 && !t[1].isWhitespace()
    }

    /** Reads [text] as a command, with the room's settings [dj] (null when this phone hosts; see [hosting]). */
    fun parse(text: String, dj: DjSettings?, hosting: Boolean): Parsed {
        val t = text.trim()
        if (!looksLikeCommand(t)) return Parsed.Plain
        val body = t.substring(1)
        val name = body.substringBefore(' ').lowercase().trim()
        val rest = body.substringAfter(' ', "").trim()
        return when (name) {
            "ayuda", "help", "?" -> Parsed.Local(help(dj, hosting))
            "dj" -> Parsed.Local(help(dj, hosting))
            "cola", "queue", "coladj" -> queue(rest, dj, hosting)
            "cancion", "canción", "song", "tema" -> song(rest, dj, hosting)
            else -> Parsed.Plain
        }
    }

    private fun allowed(dj: DjSettings?, hosting: Boolean, what: (DjSettings) -> Boolean): Boolean =
        if (hosting) dj?.on == true && what(dj) else dj != null && dj.on && what(dj)

    private fun help(dj: DjSettings?, hosting: Boolean): List<String> {
        val list = enabled(dj)
        if (list.isEmpty()) {
            return listOf(
                Tr.t("The DJ is off in this room"),
                if (hosting) Tr.t("Turn it on in the room's settings to let people ask it for music") else Tr.t("Only the host can turn it on"),
            )
        }
        return listOf(Tr.t("What you can ask the DJ")) + list.map { (cmd, what) -> "$cmd — $what" }
    }

    private fun queue(rest: String, dj: DjSettings?, hosting: Boolean): Parsed {
        if (!allowed(dj, hosting) { it.queue }) return Parsed.Local(help(dj, hosting))
        val count = rest.substringBefore(' ').toIntOrNull()?.coerceIn(1, 100)
        val what = if (count != null) rest.substringAfter(' ', "").trim() else rest
        if (count == null || what.isEmpty()) {
            return Parsed.Local(listOf(Tr.t("Ask like this: /queue 10 reggaeton to dance to — how many songs, then what they should be like")))
        }
        return Parsed.Request("queue", what, count)
    }

    private fun song(rest: String, dj: DjSettings?, hosting: Boolean): Parsed {
        if (!allowed(dj, hosting) { it.song }) return Parsed.Local(help(dj, hosting))
        if (rest.isEmpty()) return Parsed.Local(listOf(Tr.t("Ask like this: /song despacito, or a piece of the lyric: /song quiero respirar tu cuello")))
        return Parsed.Request("song", rest, 1)
    }
}
