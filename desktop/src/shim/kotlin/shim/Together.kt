// Listen together on the desktop: the phone's room, run against the desktop's player. The
// room types are the phone's own (Together.kt in core), word for word — the chat's ids and
// read ticks, replies, reactions, typing, the room's shared queue, stickers, GIFs — so the
// room protocol (RoomSession and the rest, compiled as they are) speaks to phones and the
// web player alike. Voice notes, talk and the room's call run through the desktop's own
// recorder and player (RoomVoice.kt): the microphone by way of Java Sound, the AAC by way
// of the FFmpeg the desktop already plays through.
package com.opentune.data.together

import android.content.Context
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import com.opentune.data.settings.AppSettings
import androidx.core.content.edit
import com.opentune.data.model.Song
import com.opentune.desktop.DesktopVoicePlayer
import com.opentune.desktop.DesktopVoiceRecorder
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject

object Together {
    const val KIND = 21420
    /**
     * The public relays a room listens on and publishes through. Each was
     * tried the way a room uses it — signed events every two seconds for a
     * minute — and only those that took every one are listed. Left out, for
     * what they did: relay.damus.io (bans after six events), nos.lol,
     * nostr.mom and relay.nostr.band (no longer answer), nostr-pub.wellorder.net
     * (503) and nostr.oxtr.dev (blocks this kind). The house's own relay
     * (see [ownRelay]) comes ahead of all of them when one is set.
     */
    val RELAYS = listOf(
        "wss://relay.primal.net",
        "wss://relay.snort.social",
        "wss://relay.nostr.net",
        "wss://offchain.pub",
        "wss://dev.relay.stream",
        "wss://bucket.coracle.social",
        "wss://blossom.circum.space",
        "wss://gnostr.com",
        "wss://bitcoiner.social",
        "wss://hasky.chat",
        "wss://archive.purplerelay.com",
        "wss://fanfares.nostr1.com",
    )

    /**
     * The jam by the house's tunnel (see SERVIDOR-DEBIAN.md): the room travels
     * by the Debian's own relay instead of the public ones. The host's choice
     * is the room's: a guest follows whichever the host uses (see
     * [watchTransport]), so this switch matters when hosting.
     */
    fun jamTunnel(): Boolean = prefs?.getBoolean("jam_tunnel", false) ?: false

    fun setJamTunnel(on: Boolean) {
        prefs?.edit { putBoolean("jam_tunnel", on) }
        JamLog.event("relay", if (on) "the jam will travel by the house's tunnel" else "the jam will travel by the public relays")
    }

    /** The jam's own server (see SERVIDOR-DEBIAN.md): its address and token, kept apart from the music proxy's. */
    fun jamUrl(): String = prefs?.getString("jam_url", "") ?: ""

    fun jamToken(): String = prefs?.getString("jam_token", "") ?: ""

    fun setJamServer(url: String, token: String) {
        prefs?.edit { putString("jam_url", url.trim()); putString("jam_token", token.trim()) }
    }

    /**
     * The tunnel's relay, from the jam's own address and token ([jamUrl], [jamToken] — never the
     * music proxy's, which is for the sound alone): `wss://<address>/relay?token=<token>`, or
     * `ws://` when the address is `http://`. Null when no address is set or it isn't a web
     * address. It never throws: a room that can't use the tunnel goes by the public relays.
     */
    fun tunnelRelay(): String? = runCatching {
        var base = jamUrl().trim().trimEnd('/')
        if (base.isEmpty()) return@runCatching null
        // An address given as the relay itself (wss:// or ws://) is understood too.
        val givenRelay = base.startsWith("ws://", true) || base.startsWith("wss://", true)
        val secure = !base.startsWith("ws://", true)
        if (givenRelay) base = "http://" + base.substringAfter("://")
        // Parsed only to check the address and take its parts: the relay's own scheme is built as text.
        val http = base.toHttpUrlOrNull() ?: return@runCatching null
        val port = if (http.port == 80 || http.port == 443) "" else ":${http.port}"
        val token = jamToken().trim()
        // ws:// for an http:// address or a ws:// one; wss:// for the rest.
        (if (if (givenRelay) !secure else http.scheme == "http") "ws://" else "wss://") + http.host + port + "/relay" +
            (if (token.isEmpty()) "" else "?token=" + java.net.URLEncoder.encode(token, "UTF-8"))
    }.getOrNull()

    /** The relays a room uses: the tunnel's one, or the public ones when there's no tunnel to use. */
    fun relayUrls(tunnel: Boolean): List<String> = if (tunnel) listOfNotNull(tunnelRelay()).ifEmpty { RELAYS } else RELAYS

    /** Which way the guest in this room should try: the house's setting, unless the host was found to use the other (see [watchTransport]). */
    private var forceTunnel: Boolean? = null
    /** The ways already tried for the room being joined, so a host that isn't there isn't chased forever. */
    private val triedTunnel = HashSet<Boolean>()

    /**
     * The room follows the host: a guest that hears no host where it looked
     * tries the other way once, and a guest whose host goes silent for good
     * does too. Only one way is ever connected at a time — the battery
     * cost of both is what the tunnel exists to avoid.
     */
    private fun watchTransport(code: RoomCode, name: String, tunnel: Boolean) {
        val other = !tunnel
        if (!otherAvailable(other)) return
        main.launch {
            kotlinx.coroutines.delay(12_000)
            var r = _room.value ?: return@launch
            if (r.code != code) return@launch
            if (r.phase != Phase.Live && r.phase != Phase.Waiting && other !in triedTunnel) {
                JamLog.event("relay", "no host where this phone looked (${transportName(tunnel)}): trying ${transportName(other)}")
                switchTransport(code, name, other)
                return@launch
            }
            var lostSince = 0L
            while (true) {
                kotlinx.coroutines.delay(5_000)
                r = _room.value ?: return@launch
                if (r.code != code) return@launch
                if (r.phase == Phase.LostHost) {
                    val now = System.currentTimeMillis()
                    if (lostSince == 0L) lostSince = now
                    if (now - lostSince > 40_000 && other !in triedTunnel) {
                        JamLog.event("relay", "the host went silent on ${transportName(tunnel)}: trying ${transportName(other)}")
                        switchTransport(code, name, other)
                        return@launch
                    }
                } else lostSince = 0L
            }
        }
    }

    private fun switchTransport(code: RoomCode, name: String, tunnel: Boolean) {
        triedTunnel += tunnel
        forceTunnel = tunnel
        // The room on the old way is closed first: left alone it kept knocking on the relays and
        // spending the battery for a host that isn't there.
        session?.stop(saying = false)
        session = null
        start(code, name, hosting = false)
    }

    private fun otherAvailable(tunnel: Boolean) = !tunnel || tunnelRelay() != null

    private fun transportName(tunnel: Boolean) = if (tunnel) "the house's tunnel" else "the public relays"

    enum class Phase { Connecting, FindingHost, Waiting, Live, LostHost, Ended }

    data class ChatLine(
        val name: String,
        val text: String,
        val mine: Boolean = false,
        val system: Boolean = false,
        val at: Long = System.currentTimeMillis(),
        val fromId: String? = null,
        /** This line's own name, carried by the message (see [Room.seenIds]). */
        val id: String = "",
        /** A voice note or a piece of talk, instead of text. */
        val voice: VoiceClip? = null,
        /** A sticker as sent: base64 of a small image, from this computer's pack (see [Stickers]). */
        val sticker: String? = null,
        /** A GIF by its URL, carried by the message only as the link. */
        val gif: String? = null,
        /** The line this one answers, dragged out of on this computer or another (see [Msg.Reply]). */
        val reply: Msg.Reply? = null,
        /** A line of the DJ's (see [DjCommands]): shown under «DJ», in the room's own style. */
        val dj: Boolean = false,
    ) {
        /** The line as a reply names it: its kind for a picture or a clip, its own words for words. */
        fun preview(): String = when {
            voice != null -> com.opentune.i18n.Tr.t("voice note")
            sticker != null -> com.opentune.i18n.Tr.t("sticker")
            gif != null -> com.opentune.i18n.Tr.t("GIF")
            else -> text
        }
    }

    /** A voice clip as it arrives: AAC frames with the codec's setup, see [VoiceFrames]. */
    class VoiceClip(val id: String, val cfg: ByteArray?, val frames: List<ByteArray>, val ms: Long, val complete: Boolean, val live: Boolean)

    /** An emoji a chat line wears: which, who set it, and whether this computer did (see [Msg.React]). */
    data class Reaction(val emoji: String, val by: String, val mine: Boolean)

    data class Room(
        val code: RoomCode,
        val hosting: Boolean,
        val myName: String,
        val phase: Phase = Phase.Connecting,
        val relays: Int = 0,
        val members: List<Member> = emptyList(),
        val hostName: String? = null,
        val open: Boolean = false,
        val chat: List<ChatLine> = emptyList(),
        val track: Track? = null,
        val hostPrivate: Boolean = false,
        /** The room's queue, as everyone sees it: what's to come, each with who put it there. */
        val queue: List<Track> = emptyList(),
        /** Member ids of the people writing right now. */
        val typing: List<String> = emptyList(),
        /** A guest who paused for themselves; the room plays on without them. */
        val holding: Boolean = false,
        val endedReason: String? = null,
        /** This computer's id in [members]. */
        val myId: String? = null,
        /** Of this computer's own chat lines, the ones someone has had on screen (see [Msg.Read]). */
        val seenIds: Set<String> = emptySet(),
        /** Of this computer's own chat lines, the ones another listener said it HOLDS (see [Msg.Ack]): two ticks. */
        val ackedIds: Set<String> = emptySet(),
        /** Of this computer's own chat lines, the ones not yet handed to any relay: still a clock (see [RoomSession.say]). */
        val sendingIds: Set<String> = emptySet(),
        /** Of OTHERS' chat lines, the ones this computer has told the room it read (see [RoomSession.readChat]): the rest are unread. */
        val readMine: Set<String> = emptySet(),
        /** For the host: people who knocked, waiting to be let in or turned away. */
        val requests: List<Member> = emptyList(),
        /** For the host: knocking needs approval; off lets anyone with the code straight in. */
        val askToJoin: Boolean = true,
        /** Member ids of the people talking right now (others; this computer's own talk is [Together.speaking]). */
        val talking: List<String> = emptyList(),
        /** Playback as the room last heard it: paused ([playing] false) or rolling, at [posMs] when the local clock said [posAt]. */
        val playing: Boolean = false,
        val posMs: Long = 0,
        val posAt: Long = 0,
        /** The emoji each chat line wears, by line id: what arrived, from whom (see [Msg.React]). */
        val reactions: Map<String, List<Reaction>> = emptyMap(),
        /** What the host lets the DJ do (see [DjSettings]); null when the room has none. */
        val dj: DjSettings? = null,
    ) {
        val following get() = !hosting && phase == Phase.Live

        /** How far into [track] the room is right now, by the clocks and whether it rolls. */
        fun nowMs(now: Long = System.currentTimeMillis()): Long =
            if (playing) posMs + (now - posAt).coerceAtLeast(0) else posMs
    }

    /** A playback control pressed on a guest's computer. */
    sealed interface Control {
        data object PlayPause : Control
        data object Next : Control
        data object Previous : Control
        data class Seek(val positionMs: Long) : Control
    }

    private val _room = MutableStateFlow<Room?>(null)
    val room: StateFlow<Room?> = _room.asStateFlow()

    /** Short messages for the window to show, like "Only the host can skip". */
    private val _notices = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val notices: SharedFlow<String> = _notices.asSharedFlow()

    // One at a time, as the phone's main thread runs a room.
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val main = CoroutineScope(SupervisorJob() + Dispatchers.Default.limitedParallelism(1))
    private var player: RoomPlayer? = null
    private var session: RoomSession? = null
    private var prefs: android.content.SharedPreferences? = null
    private var appContext: Context? = null

    fun init(context: Context) {
        appContext = context.applicationContext
        prefs = context.getSharedPreferences("together", Context.MODE_PRIVATE)
        // The house's own upload server, if the settings gave one (see
        // [GifLinks.ownHost] and SERVIDOR-DEBIAN.md).
        GifLinks.loadOwnHost(context)
        Stickers.init(context)
        JamLog.init(context)
        // The computer's black box has no cap: the phone keeps its last 400KB,
        // a desktop session keeps everything, so a problem from hours back can
        // still be read (exported and emptied from Settings, the Listen
        // together pane).
        JamLog.capBytes = 0L
        JamLog.event("room", "NepTune started on the desktop")
        _picksPlayNow.value = prefs?.getBoolean("picks_play_now", false) ?: false
        _talkMuted.value = prefs?.getBoolean("talk_muted", false) ?: false
        _talkVolume.value = prefs?.getFloat("talk_volume", 1f) ?: 1f
        _micGain.value = prefs?.getFloat("mic_gain", 1.5f) ?: 1.5f
        voicePlayer?.stop()
        voicePlayer = DesktopVoicePlayer().apply { onPlaying = { id -> _playingClip.value = id } }
    }

    internal fun attach(player: RoomPlayer) { this.player = player }

    /** The app's own context, for the shared code that asks for one (the sticker pack's import). */
    internal fun context(): Context? = appContext

    // ---- the room's people ----------------------------------------------------------------

    /** Whether people who knock wait for approval in rooms this computer hosts. */
    val askToJoin: Boolean get() = prefs?.getBoolean("ask_to_join", true) ?: true

    fun approve(id: String) = session?.approve(id)
    fun reject(id: String) = session?.reject(id)
    fun remove(id: String) = session?.remove(id)

    fun setAskToJoin(on: Boolean) {
        prefs?.edit { putBoolean("ask_to_join", on) }
        session?.setAskToJoin(on)
    }

    /** What the host lets the DJ do, as the settings left it (see [DjSettings]). */
    val dj: DjSettings
        get() = DjSettings(
            on = prefs?.getBoolean("dj_on", false) ?: false,
            queue = prefs?.getBoolean("dj_queue", true) ?: true,
            song = prefs?.getBoolean("dj_song", true) ?: true,
            fill = prefs?.getBoolean("dj_fill", true) ?: true,
        )

    /** The host's DJ settings: kept, and said to the room at once (see [RoomSession.setDj]). */
    fun setDj(settings: DjSettings) {
        prefs?.edit {
            putBoolean("dj_on", settings.on)
            putBoolean("dj_queue", settings.queue)
            putBoolean("dj_song", settings.song)
            putBoolean("dj_fill", settings.fill)
        }
        session?.setDj(settings)
    }

    private val _picksPlayNow = MutableStateFlow(false)
    /** As a guest, a song picked starts for everyone (when the host allows it) rather than joining the queue. */
    val picksPlayNow: StateFlow<Boolean> = _picksPlayNow.asStateFlow()

    fun setPicksPlayNow(on: Boolean) {
        _picksPlayNow.value = on
        prefs?.edit { putBoolean("picks_play_now", on) }
    }

    /** The name last used in a room, to fill in next time. */
    var savedName: String
        get() = prefs?.getString("name", null).orEmpty()
        private set(value) { prefs?.edit { putString("name", value) } }

    /** A room that couldn't be opened or joined: said in the log and on the screen, never a crash. */
    private fun roomFailure(what: String, e: Throwable) {
        JamLog.event("error", "$what failed: ${e.javaClass.simpleName}${e.message?.let { " — ${it.take(120)}" } ?: ""}")
        notice(com.opentune.i18n.Tr.t("The room couldn't be opened. Try again."))
    }

    fun create(name: String): RoomCode? {
        leave()
        val code = RoomCode.generate()
        try { start(code, name, hosting = true) } catch (e: Exception) { roomFailure("opening the room", e); return null }
        return code
    }

    fun join(code: RoomCode, name: String) {
        if (session?.code == code && _room.value?.phase != Phase.Ended) return
        leave()
        forceTunnel = null
        try { start(code, name, hosting = false) } catch (e: Exception) { roomFailure("joining the room", e) }
    }

    private fun start(code: RoomCode, name: String, hosting: Boolean) {
        val clean = name.trim().take(30).ifBlank { "Someone" }
        savedName = clean
        _room.value = Room(code, hosting, clean)
        val p = player ?: return
        val filter = buildJsonObject {
            put("kinds", JsonArray(listOf(JsonPrimitive(KIND))))
            put("#t", JsonArray(listOf(JsonPrimitive(code.tag))))
            put("since", JsonPrimitive(System.currentTimeMillis() / 1000 - 10))
        }
        val talk = TalkSink { id, _, cfg, frames, done -> if (!_talkMuted.value) voicePlayer?.talk(id, cfg, frames, done) }
        // The host's way is the room's: it uses what its own settings say. A guest starts
        // with its own and follows the host (see [watchTransport]).
        val tunnel = if (hosting) { triedTunnel.clear(); jamTunnel() } else (forceTunnel ?: jamTunnel()).also { triedTunnel += it }
        val urls = relayUrls(tunnel)
        JamLog.event("relay", if (urls.isEmpty()) "the jam would go by the house's tunnel, but no address is set: the public relays carry it" else "the room travels by ${transportName(tunnel)}")
        session = RoomSession(
            code, clean, hosting, p, RelayPool(if (urls.isEmpty()) RELAYS else urls, listOf(filter), if (tunnel) 1 else RelayPool.PUBLISH_TO), _room, ::notice, main, askToJoin, talk,
            chatLog = RoomChatLog(appContext ?: return, code.tag),
        ).also { it.start(); if (hosting) it.setDj(dj) }
        if (!hosting) watchTransport(code, clean, tunnel)
    }

    fun leave() {
        endCall()
        stopVoice()
        voicePlayer?.stop()
        session?.stop(saying = true)
        session = null
        _room.value = null
        _chatOnScreen.value = false
        pageChatOn = false
        panelChatOn = false
    }

    fun setOpen(open: Boolean) = session?.setOpen(open)

    // ---- the room's chat ------------------------------------------------------------------

    /** Says [text] to the room, or a [sticker] (as sent, see [Stickers.bytes]) or a GIF by [gif] URL; [reply] answers another line (see [Msg.Reply]). */
    fun say(text: String, sticker: String? = null, gif: String? = null, reply: Msg.Reply? = null) = session?.say(text, sticker, gif, reply)

    /** A chat line as a reply to carry with a message (see [Msg.Reply]): whose it was, and enough of it to show. */
    fun replyTo(line: ChatLine): Msg.Reply? =
        if (line.system || line.id.isEmpty()) null else Msg.Reply(line.id, line.name, line.preview())

    /** Sets [emoji] on chat line [id] — the same one again takes this computer's off (see [Msg.React]). */
    fun react(id: String, emoji: String) = session?.react(id, emoji)

    /**
     * Whether a chat is on screen right now — the room's own page — so a message arriving is
     * news worth a notice only when it ISN'T being seen already. The phone also has the queue
     * panel's chat; the desktop's room page is the one place its chat lives.
     */
    private val _chatOnScreen = MutableStateFlow(false)
    val chatOnScreen: StateFlow<Boolean> = _chatOnScreen.asStateFlow()

    /** The room's own page shows its chat: [on] while it's on screen. */
    fun pageChat(on: Boolean) { _chatOnScreen.value = on || panelChatOn }

    /** The queue panel's chat, on the phone; the desktop has no panel, so this only joins [pageChat]. */
    fun panelChat(on: Boolean) { panelChatOn = on; _chatOnScreen.value = on || pageChatOn }

    @Volatile private var pageChatOn = false
    @Volatile private var panelChatOn = false

    /**
     * The room's chat is on screen: its senders are told their lines were
     * read, the way a message app ticks them (see [Msg.Read]). Called by the
     * room's page when it opens and whenever lines arrive on it.
     */
    fun readChatNow() = session?.readChat()

    // ---- the room's queue -----------------------------------------------------------------

    /** Moves the room's queue entry at [from] to [to], as the queue is shown. */
    fun moveSong(from: Int, to: Int) = session?.queueMove(from, to)

    /** Takes [track] out of the room's queue. */
    fun removeSong(track: Track) = session?.queueRemove(track)

    /** Says this computer's writer is writing in the chat, or has stopped. */
    fun type(on: Boolean) = session?.type(on)

    /**
     * Adds [song] to the room's queue: straight in for the host, as a request for a
     * guest; or, for a guest who chose [picksPlayNow], plays it for everyone.
     */
    fun suggest(song: Song): Boolean = session?.suggest(song, now = _picksPlayNow.value) ?: false

    /** Like [suggest], but the host's copy goes in next rather than last. */
    fun suggestNext(song: Song): Boolean = session?.suggestNext(song) ?: false

    /** Marks [songs] as the host's own pick, played on this computer (see [RoomSession.markMine]). */
    fun markMine(songs: List<Song>) = session?.markMine(songs)

    /**
     * For a guest following a room, sends [control] to the host instead of
     * acting on it here. True when the room took it, so the caller does
     * nothing locally.
     */
    fun intercept(control: Control): Boolean = session?.intercept(control) ?: false

    // ---- voice: notes, talk and the room's call -------------------------------------------

    private val _talkMuted = MutableStateFlow(false)
    /** Whether the room's voices are muted for this listener (see [setTalkMuted]). */
    val talkMuted: StateFlow<Boolean> = _talkMuted.asStateFlow()

    fun setTalkMuted(on: Boolean) {
        _talkMuted.value = on
        prefs?.edit { putBoolean("talk_muted", on) }
        if (on) voicePlayer?.stopTalk()
    }

    private val _talkVolume = MutableStateFlow(1f)
    /** How loud the room's voices are, 0..2. */
    val talkVolume: StateFlow<Float> = _talkVolume.asStateFlow()

    fun setTalkVolume(volume: Float) {
        _talkVolume.value = volume
        prefs?.edit { putFloat("talk_volume", volume) }
        voicePlayer?.setVolume(volume)
    }

    private val _micGain = MutableStateFlow(1.5f)
    /** How much the microphone is turned up before it's sent, 1..3. */
    val micGain: StateFlow<Float> = _micGain.asStateFlow()

    fun setMicGain(gain: Float) {
        _micGain.value = gain
        prefs?.edit { putFloat("mic_gain", gain) }
    }

    private val _playingClip = MutableStateFlow<String?>(null)
    /** The voice note playing from the chat, by clip id; null when none (see [playClip]). */
    val playingClip: StateFlow<String?> = _playingClip.asStateFlow()

    private val _recording = MutableStateFlow<Boolean?>(null)
    /** Recording now: true for talk, false for a voice note, null when not. */
    val recording: StateFlow<Boolean?> = _recording.asStateFlow()
    private var recorder: DesktopVoiceRecorder? = null

    private var voicePlayer: DesktopVoicePlayer? = null

    /**
     * Starts recording: [live] talk, heard by everyone as it's said, or a
     * voice note sent when it's done. The microphone is the computer's own.
     */
    fun startVoice(live: Boolean): Boolean {
        val s = session ?: return false
        if (recorder?.isRecording == true) return false
        JamLog.event("voice", if (live) "talk started" else "a voice note started")
        val id = java.util.UUID.randomUUID().toString().take(12)
        var seq = 0
        var all = mutableListOf<ByteArray>()
        var cfg: ByteArray? = null
        val r = DesktopVoiceRecorder(if (live) 30_000 else 60_000) { pieceCfg, frames, ms, last ->
            main.launch {
                if (pieceCfg != null) cfg = pieceCfg
                // Talk is heard and gone; only a note keeps every frame, to show in the chat.
                if (!live) all += frames
                s.sendVoice(id, seq++, pieceCfg, frames, ms, last, live, all.toList(), cfg)
                if (last) { _recording.value = null; if (live) _speaking.value = false }
            }
        }
        if (!r.start()) { notice("Couldn't use the microphone"); JamLog.event("voice", "the microphone wouldn't open: ${if (live) "talk" else "a voice note"} failed to start"); return false }
        recorder = r
        _recording.value = live
        if (live) _speaking.value = true
        return true
    }

    fun stopVoice() {
        if (_inCall.value) return
        if (recorder?.isRecording == true) JamLog.event("voice", "the voice note is being sent")
        recorder?.stop()
        recorder = null
    }

    // ---- call: an open mic that sends only while you speak ----

    private val _inCall = MutableStateFlow(false)
    /** This computer is in the room's call: its mic is open and speech goes out as it's said. */
    val inCall: StateFlow<Boolean> = _inCall.asStateFlow()

    private val _callMuted = MutableStateFlow(false)
    val callMuted: StateFlow<Boolean> = _callMuted.asStateFlow()

    private val _speaking = MutableStateFlow(false)
    /** This computer's own voice is going out right now (talk held, or speech in a call). */
    val speaking: StateFlow<Boolean> = _speaking.asStateFlow()

    /**
     * Joins the call. Each stretch of speech goes out as live talk, so
     * everyone with the room's voices on hears it as it's said; silence sends
     * nothing.
     */
    fun startCall(): Boolean {
        val s = session ?: return false
        if (recorder?.isRecording == true) return false
        var id = newClipId()
        var seq = 0
        _callMuted.value = false
        val r = DesktopVoiceRecorder(
            maxMs = 6L * 60 * 60 * 1000, gate = true,
            onSpeaking = { on -> main.launch { _speaking.value = on } },
        ) { cfg, frames, ms, last ->
            val clip = id
            val n = seq++
            if (last) { id = newClipId(); seq = 0 }
            main.launch { s.sendVoice(clip, n, cfg, frames, ms, last, live = true, allFrames = emptyList(), allCfg = null) }
        }
        if (!r.start()) { notice("Couldn't use the microphone"); JamLog.event("voice", "the microphone wouldn't open: the call failed to start"); return false }
        recorder = r
        _inCall.value = true
        JamLog.event("voice", "joined the room's call")
        return true
    }

    fun setCallMuted(on: Boolean) {
        _callMuted.value = on
        recorder?.muted = on
    }

    fun endCall() {
        if (!_inCall.value) return
        _inCall.value = false
        _speaking.value = false
        JamLog.event("voice", "left the room's call")
        recorder?.stop()
        recorder = null
    }

    private fun newClipId() = java.util.UUID.randomUUID().toString().take(12)

    /** Plays a clip from the chat, or stops it if it's the one playing. */
    fun playClip(clip: VoiceClip) {
        val cfg = clip.cfg ?: return
        voicePlayer?.play(clip.id, cfg, clip.frames)
    }

    private fun notice(text: String) {
        _notices.tryEmit(text)
    }
}
