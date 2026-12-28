package com.opentune.data.together

import com.opentune.data.isYouTubeId
import com.opentune.data.model.Song
import com.opentune.data.radio.Radio
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** A song as a room passes it around: enough for another phone to play it. */
@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val thumb: String? = null,
    val length: String? = null,
    val album: String? = null,
    /** For a radio station, the station itself, since its stream isn't looked up by id. */
    val station: Radio.Station? = null,
    /** Who put this song in the room's queue, by name; the host, for what it plays itself. */
    val by: String? = null,
) {
    fun toSong() = Song(videoId = id, title = title, artist = artist, thumbnailUrl = thumb, durationText = length, albumName = album)

    companion object {
        /** The track for [song], or null for one only this phone can play (its own files, a private server). */
        fun of(song: Song, by: String? = null): Track? = when {
            isYouTubeId(song.videoId) -> Track(song.videoId, song.title, song.artist, song.thumbnailUrl, song.durationText, song.albumName, by = by)
            Radio.isRadio(song.videoId) -> Radio.station(song.videoId)?.let { Track(song.videoId, song.title, song.artist, song.thumbnailUrl, station = it, by = by) }
            else -> null
        }
    }
}

@Serializable
data class Member(val id: String, val name: String, val host: Boolean = false)

/** Everything said in a room. Sent encrypted; relays never see these. */
@Serializable
sealed interface Msg {
    /** A guest arriving, and asking for the room's state. */
    @Serializable @SerialName("hello") data class Hello(val name: String) : Msg

    /** A guest still here. */
    @Serializable @SerialName("here") data class Here(val name: String) : Msg

    @Serializable @SerialName("bye") data object Bye : Msg

    /** The host's playback, sent on every change and every few seconds. */
    @Serializable @SerialName("state")
    data class State(
        val seq: Long,
        val host: String,
        val track: Track? = null,
        /** The host is playing something guests can't (a file on their phone). */
        val private: Boolean = false,
        val playing: Boolean = false,
        /** Position in ms at host time [at]. */
        val pos: Long = 0,
        val at: Long = 0,
        val next: List<Track> = emptyList(),
        /**
         * The room's queue is the one the last state with [next] carried: left out of
         * this one so a two-second heartbeat doesn't repeat every title and cover.
         */
        val nextSame: Boolean = false,
        val members: List<Member> = emptyList(),
        /** Guests may control playback, not only add songs. */
        val open: Boolean = false,
        /**
         * What the host lets the DJ do (see [DjSettings]); null or off when the
         * room has no DJ. Older versions that don't know the field skip it.
         */
        val dj: DjSettings? = null,
    ) : Msg

    /** The host closed the room. */
    @Serializable @SerialName("end") data object End : Msg

    /** Clock check: [c] is the asker's clock. */
    @Serializable @SerialName("ping") data class Ping(val c: Long) : Msg

    /** The host's answer: [h] is the host's clock when it answered. */
    @Serializable @SerialName("pong") data class Pong(val c: Long, val h: Long, val to: String) : Msg

    /** A guest asking the host to do something: play, pause, seek, next, previous or add. */
    @Serializable @SerialName("ask") data class Ask(val action: String, val pos: Long = 0, val track: Track? = null, /** For "move": where in the queue it goes. */ val to: Int = 0) : Msg

    /** Whose message a reply answers, and enough of it to show without the history: see [Chat.reply]. */
    @Serializable
    data class Reply(val id: String, val name: String, val text: String)

    @Serializable @SerialName("chat")
    data class Chat(
        val text: String,
        /** A sticker as sent, base64 of a small image (see [Together]'s sticker pack). */
        val sticker: String? = null,
        /** A GIF by its URL, not carried by the message. */
        val gif: String? = null,
        /** This line's own name, so its sender can be told when it's been read (see [Read]). */
        val id: String = "",
        /** The message this one answers, when it was dragged out of (see [Reply]); null for a plain line. */
        val reply: Reply? = null,
    ) : Msg

    // ---- The DJ (see [DjCommands]): a request goes to the host alone, never to the room. ----

    /**
     * Someone asking the host's DJ for something: [action] is "queue" (a queue
     * of [count] songs like [text] describes) or "song" (one song named or
     * described by [text]). Carries the asker's chat line [id] so the answer can name it.
     */
    @Serializable @SerialName("djreq") data class DjRequest(val action: String, val text: String, val count: Int = 1, val id: String = "") : Msg

    /**
     * A line of the DJ's. With [to] empty it's the room's to see, as a line under
     * the name «DJ»; with [to] set it's for that member alone — the choices it
     * offers before playing a song ([kind] "confirm"), or why it couldn't ("notice").
     */
    @Serializable @SerialName("djsay") data class DjSay(val text: String, val to: String = "", val kind: String = "line", val options: List<String> = emptyList()) : Msg

    /** Someone is writing, or has stopped; not kept, only shown. */
    @Serializable @SerialName("typing") data class Typing(val on: Boolean) : Msg

    /**
     * The chat lines this phone HOLDS, named as they were sent (see [Chat.id]):
     * their senders tick them as arrived, the way a message app does. Only
     * ids of OTHERS' lines travel in it, and they travel batched.
     */
    @Serializable @SerialName("ack") data class Ack(val ids: List<String>) : Msg

    /**
     * An emoji set on a chat line by whoever sent this: [id] names the line,
     * [emoji] is it — empty takes the sender's own reaction back off. Not
     * kept as a chat line; it shows on the line it belongs to.
     */
    @Serializable @SerialName("react") data class React(val id: String, val emoji: String) : Msg

    /**
     * The chat lines this phone has on screen, named as they were sent (see
     * [Chat.id]): their senders tick them as seen, the way a message app
     * does. Only ids of OTHERS' lines travel in it.
     */
    @Serializable @SerialName("read") data class Read(val ids: List<String>) : Msg

    // ---- The lobby: sealed with the room code, so anyone with the code can knock. ----

    /** The host telling a guest who knocked to wait to be let in. */
    @Serializable @SerialName("pending") data class Pending(val to: String, val host: String) : Msg

    /** The host letting [to] in: the room key, sealed for [to] alone (see [RoomKey.wrapFor]). */
    @Serializable @SerialName("admit") data class Admit(val to: String, val key: String, val epoch: Int, val host: String) : Msg

    /** The host turning [to] away, or, with [removed], putting them out of the room. */
    @Serializable @SerialName("deny") data class Deny(val to: String, val removed: Boolean = false, val host: String = "") : Msg

    // ---- In the room, sealed with the room key. ----

    /**
     * Part of a voice clip: [data] is AAC frames (see [VoiceFrames]), about a
     * second's worth, numbered from 0 by [seq]. The first carries the codec's
     * setup in [cfg]. A [live] clip is talk, played as it arrives; otherwise
     * it's a voice note, shown in the chat once [last] is in.
     */
    @Serializable @SerialName("voice")
    data class Voice(
        val id: String,
        val seq: Int,
        val data: String,
        val last: Boolean = false,
        val live: Boolean = false,
        val cfg: String? = null,
        /** Length of the clip so far, in ms. */
        val ms: Long = 0,
    ) : Msg

    companion object {
        /** Whether [m] travels in the lobby, under the room code, rather than under the room key. */
        fun inLobby(m: Msg) = m is Hello || m is Bye || m is Pending || m is Admit || m is Deny || m is End
        val json = Json { classDiscriminator = "t"; ignoreUnknownKeys = true; encodeDefaults = false }
        fun encode(m: Msg) = json.encodeToString(serializer(), m)
        fun decode(s: String): Msg? = runCatching { json.decodeFromString(serializer(), s) }.getOrNull()
    }
}

/** How far a guest should be into the song right now, given the host's last [state] and the clock gap. */
internal fun targetPosition(state: Msg.State, localNow: Long, offsetMs: Long): Long =
    if (!state.playing) state.pos else (state.pos + (localNow + offsetMs - state.at)).coerceAtLeast(0)

/**
 * The host clock's lead over ours from one ping: it answered at [hostAt],
 * which we take to be halfway through the round trip.
 */
internal fun clockOffset(sentAt: Long, hostAt: Long, receivedAt: Long): Long = hostAt - (sentAt + (receivedAt - sentAt) / 2)
