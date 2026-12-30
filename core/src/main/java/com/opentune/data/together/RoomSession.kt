package com.opentune.data.together

import com.opentune.data.DebugLog as Log
import com.opentune.data.model.Song
import com.opentune.data.radio.Radio
import com.opentune.data.together.Together.ChatLine
import com.opentune.data.together.Together.Control
import com.opentune.data.together.Together.Phase
import com.opentune.data.together.Together.Room
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** What a room needs from the player. */
internal interface RoomPlayer {
    val connected: StateFlow<Boolean>
    val currentSong: StateFlow<Song?>
    val queue: StateFlow<List<Song>>
    val upNext: StateFlow<List<Int>>
    val currentIndex: StateFlow<Int>
    val playWhenReady: StateFlow<Boolean>
    val isBuffering: StateFlow<Boolean>
    /** Fires when the position is moved by hand. */
    val seeks: SharedFlow<Unit>
    fun currentPositionMs(): Long
    /** Plays a touch faster or slower than normal; 1 is normal. */
    fun setRate(rate: Float)
    fun play()
    fun pause()
    fun seekTo(positionMs: Long)
    fun seekToItem(index: Int, positionMs: Long)
    fun playAll(songs: List<Song>, startIndex: Int, shuffle: Boolean, source: String?, startPositionMs: Long)
    fun replaceUpcoming(songs: List<Song>)
    fun addToQueue(song: Song)
    /** Queues [song] to play after what's playing now. */
    fun playNext(song: Song)
    /** Starts [song] now, keeping the rest of the queue after it. */
    fun playNow(song: Song)
    fun skipNext()
    fun skipPrevious()
    /** Takes the queued song at [index] out of the queue. */
    fun removeQueueItem(index: Int)
    /** Moves the queued song at [from] to [to], both queue indices. */
    fun moveQueueItem(from: Int, to: Int)
}


/** Where a room's events go and come from; the relays in the app. */
internal interface RoomTransport {
    val events: SharedFlow<NostrEvent>
    val connected: StateFlow<Int>
    fun start()
    fun publish(event: NostrEvent): Boolean
    fun close()
    /** Reconnects now to the relays it's waiting to try again. */
    fun wake() {}
}

/**
 * The DJ's brain on the host: what decides, when someone asks by command
 * (see [DjCommands]), which songs to add. The room carries the request and
 * shows the answers; the picking of songs is the brain's, and each app
 * gives the room its own (see CAMBIOS.md for where this is going). A room
 * with no brain answers honestly that the DJ isn't connected yet.
 */
internal interface DjBrain {
    /** Someone let into the room asked the DJ for something, or the room itself did (see "fill"). */
    suspend fun ask(from: String, name: String, request: Msg.DjRequest)
}

/** Where a room's voice clips go to be heard as they arrive. */
internal fun interface TalkSink {
    /** More of clip [id], in order; [cfg] is the codec setup, [done] the clip's end. */
    fun talk(id: String, from: String, cfg: ByteArray, frames: List<ByteArray>, done: Boolean)
}

/**
 * How often the host's state goes out while playing. It used to be every
 * two seconds, to every relay at once: more radio time than a music app
 * needs, and enough for public relays to start refusing the room's events
 * (see CAMBIOS.md). Guests keep time from any one state — the song, the
 * spot and when it was said — and correct themselves between them, so a
 * state every four seconds keeps everyone in step at a third of the traffic.
 */
private const val HEARTBEAT_MS = 4_000L
/** A knock not repeated for this long is someone who gave up waiting. */
private const val REQUEST_TIMEOUT_MS = 30_000L
/** Talk with no new piece for this long has stopped. */
private const val TALK_QUIET_MS = 3_000L
/** How often a guest says it's still here. Anything else it sends counts too. */
private const val HERE_MS = 15_000L
/** A guest not heard from for this long has gone: several check-ins, all lost. */
private const val MEMBER_TIMEOUT_MS = 60_000L
/** Without a word from the host for this long, a guest says it lost touch: six heartbeats, all missing. */
private const val HOST_TIMEOUT_MS = 24_000L
/** Paused, the position stands still: the room needs checking on far less often. */
private const val PAUSED_HEARTBEAT_MS = 12_000L
/** How often the host looks at the player: a seek shows up within this, and heartbeats are sent from here. */
private const val HOST_TICK_MS = 1_000L
/** A guest not yet listed knocks again after this, doubling to [KNOCK_MAX_MS]: a fixed two seconds only fed the relays' meters. */
private const val KNOCK_MS = 2_000L
private const val KNOCK_MAX_MS = 15_000L
/** A typing sign not refreshed in this long has stopped. */
private const val TYPING_QUIET_MS = 5_000L
/** How much of the room's queue is sent and shown. */
/** How much of the player's queue a room carries: big enough to fill an evening, small enough to carry every two seconds only when it changed. */
private const val ROOM_QUEUE_SHOWN = 100
/** A not-yet-queued mark stays believed for this long before it's let go (see [RoomSession.sendState]). */
private const val ADDED_GRACE_MS = 15_000L
private const val MAX_CHAT = 100
private const val TAG = "Together"
/**
 * How far a guest may drift before it seeks back into step. Inside this it
 * plays up to [MAX_NUDGE] faster or slower until it's within [IN_STEP_MS],
 * which can't be heard and doesn't stop the music the way a seek does.
 */
internal const val DRIFT_MS = 400L
internal const val IN_STEP_MS = 25L
private const val MAX_NUDGE = 0.05f
/** A drift this size gets the whole [MAX_NUDGE]; smaller ones a share of it. */
private const val NUDGE_FULL_MS = 120f
/** How often a guest checks itself against the host. */
private const val SYNC_TICK_MS = 250L
/** After a seek or a new song, how long to let the player settle before checking again. */
private const val SETTLE_MS = 500L
/** After a guest's own button, how long to wait for the host to catch up before following it again. */
private const val LOCAL_MS = 1_500L
/**
 * How long the host's player must be stuck before the room is told it's paused. A moment's
 * rebuffer, or the song being reopened as its quality changes, isn't heard by the host — but
 * said to the room it paused every guest, and they resumed with a cut.
 */
internal const val BUFFER_GRACE_MS = 2_000L
/** A guest seeks only for a gap seen on two checks running, and never sooner than this after the last seek. */
internal const val SEEK_GAP_MS = 3_000L
/** How long a guest holds off seeking a gap its own seek couldn't move (see [afterSeekGap]). */
private const val SEEK_HOLD_MS = 30_000L
private class Member0(val name: String, var lastSeen: Long)

/** The DJ's name in the chat and on the songs it adds, and the id its lines come under. */
internal const val DJ_NAME = "DJ Nep"
/** How many songs the DJ puts in when the queue runs dry (see [DjSettings.fill]). */
private const val DJ_FILL = 10
internal const val DJ_ID = "dj"

/**
 * One phone's part in one room. The player, the relays, where the room's
 * state is published and the scope it runs in all come from outside, so
 * a host and a guest can be run against each other in a test.
 */
internal class RoomSession(
    val code: RoomCode,
    val myName: String,
    val hosting: Boolean,
    private val player: RoomPlayer,
    private val pool: RoomTransport,
    private val state: MutableStateFlow<Room?>,
    private val notice: (String) -> Unit,
    private val main: CoroutineScope,
    /** Whether people who knock wait for the host to let them in. */
    askToJoin: Boolean = true,
    private val talkSink: TalkSink = TalkSink { _, _, _, _, _ -> },
    private val chatLog: RoomChatLog? = null,
    private val hereMs: Long = HERE_MS,
    private val memberTimeoutMs: Long = MEMBER_TIMEOUT_MS,
    /** The DJ's brain on the host (see [DjNep]); the room's own unless a test hands one in. */
    djBrainFactory: ((RoomSession) -> DjBrain)? = null,
) {
    private val key = Schnorr.newPrivateKey()
    private val me = Schnorr.publicKey(key).toHex()
    /**
     * The key the room's own messages travel under. The host makes it; a
     * guest gets it only when the host lets them in. The code opens just the
     * lobby, so someone with only the code can knock but can't listen in.
     */
    @Volatile private var roomKey: RoomKey? = if (hosting) RoomKey.random(code.tag) else null
    /** Goes up each time the host changes the key, after putting someone out. */
    private var epoch = 0
    private var askToJoin = askToJoin
    private val requests = linkedMapOf<String, Member0>()
    private val outbox = Channel<Msg>(Channel.BUFFERED)
    private val jobs = mutableListOf<Job>()
    private val members = linkedMapOf<String, Member0>()
    /**
     * For the host: guests dropped for not being heard from, by name. They
     * still hold the room key, so when they turn up again they're simply
     * back, without knocking and waiting again.
     */
    private val dropped = linkedMapOf<String, String>()

    // host
    private var seq = 0L
    private var open = false
    /** What the host lets the DJ do (see [DjSettings]); carried in every state so every phone knows. */
    private var dj = DjSettings()
    /** True while the DJ is looking songs up, so a second ask doesn't pile onto the first. */
    private var djBusy = false
    /** Everything the room has played or queued, by id: the DJ never repeats any of it. */
    private val djKnown = linkedSetOf<String>()
    /** The last songs the room played, newest first: what the queue is filled from when it runs dry. */
    private val djRecent = ArrayList<Song>()
    /** Not before this: a fill that found nothing waits a minute before trying again, instead of every tick. */
    private var djFillNotBefore = 0L
    /** DJ Nep, on the host (see [DjNep]): the catalogue's answers, labelled and said, with no AI. */
    private val djBrain: DjBrain = djBrainFactory?.invoke(this) ?: DjNep(
        known = { synchronized(djKnown) { djKnown.toSet() } },
        recent = { synchronized(djRecent) { djRecent.toList() } },
        add = { songs -> djAdd(songs) },
        say = { text -> djLine(text) },
        ask = { to, text, options -> djPrivate(to, text, kind = "confirm", options = options) },
    )
    private var lastSent: Msg.State? = null
    private var lastSentLocal = 0L
    /** Who put each queued song in the room's queue, by id; songs the host plays itself need no entry. */
    private val addedBy = mutableMapOf<String, String>()
    /** When each of [addedBy]'s entries was made, so one can be noted a moment before the song lands in the queue. */
    private val addedAt = mutableMapOf<String, Long>()
    /** The last queue sent in full, to tell a change from a heartbeat that would repeat it. */
    private var lastQueue: List<Track> = emptyList()

    // guest
    private var hostKey: String? = null
    private var last: Msg.State? = null
    private var lastAt = 0L
    private var offset = 0L
    private var bestRtt = Long.MAX_VALUE
    private var settleUntil = 0L
    private var holding = false
    private var rate = 1f
    // How far ahead of the target to seek, to cover the time the seek itself
    // takes; learned from how far off each seek lands.
    private var seekLead = 150L
    private var measureSeek = false
    // A guest's own button, done here at once: until the host's state agrees
    // with it (or [LOCAL_MS] passes), states from before it aren't followed.
    private var localUntil = 0L
    /** Host: since when its player has been buffering (0 when it isn't), see [BUFFER_GRACE_MS]. */
    private var bufferingSince = 0L
    private var saidStalled = false
    // guest
    /** Checks in a row that found a gap past [DRIFT_MS], see [SEEK_GAP_MS]. */
    private var gapTicks = 0
    private var lastSeekAt = 0L
    /** The gap the last seek of ours left behind, once it settled. A gap a seek doesn't move is chasing a reading, not the song. */
    private var afterSeekGap: Long? = null
    /** A seek of ours is settling; the gap it leaves is learned once it has. */
    private var learningGap = false

    fun start() {
        update { it.copy(myId = me) }
        JamLog.event("room", "${if (hosting) "hosting" else "joining"} ${code.pretty} as $myName over ${pool::class.simpleName ?: ""}")
        // What was said before this phone was last thrown out of the room, so
        // rejoining isn't starting the conversation over (see [RoomChatLog]).
        chatLog?.load(MAX_CHAT)?.takeIf { it.isNotEmpty() }?.let { saved ->
            update { r -> if (r.chat.isEmpty()) r.copy(chat = saved) else r }
        }
        // What had already been read of it, so the ticks survive a restart.
        chatLog?.loadSeen()?.let { seen -> update { r -> if (r.seenIds.isEmpty()) r.copy(seenIds = seen) else r } }
        pool.start()
        jobs += main.launch { pool.connected.collect { n -> update { it.copy(relays = n, phase = if (it.phase == Phase.Connecting && n > 0) (if (hosting) Phase.Live else Phase.FindingHost) else it.phase) } } }
        // A dropped relay drops what it was carrying (see [readChat]): when
        // one takes us back, everything on the chat's screen is said again,
        // so the ticks a lost read owed still land.
        jobs += main.launch {
            var was = 0
            pool.connected.collect { n ->
                if (n > 0 && was == 0) {
                    JamLog.event("relay", "connected to $n relays again")
                    readChat(force = true)
                    // Held (see [holdFor]) is worth saying again too: a lost
                    // ack leaves its line a tick short of "arrived".
                    val heldAgain = state.value?.chat?.takeLast(30)?.filter { !it.mine && !it.system && it.id.isNotEmpty() }?.map { it.id } ?: emptyList()
                    if (heldAgain.isNotEmpty()) send(Msg.Ack(heldAgain))
                }
                was = n
            }
        }
        // Opening a message is AES and JSON (and, the first time, the room
        // key's derivation): done off the main thread, handled on it in order.
        // Whatever one message does wrong is said and skipped — a listener
        // must never lose the room because one message didn't open.
        jobs += main.launch {
            pool.events.collect { event ->
                if (event.pubkey == me) return@collect
                val opened = try {
                    withContext(Dispatchers.Default) {
                        roomKey?.open(event.content)?.let { Msg.decode(it)?.to(true) }
                            ?: code.open(event.content)?.let { Msg.decode(it)?.to(false) }
                    }
                } catch (e: Exception) {
                    JamLog.event("error", "opening a message failed: ${e.javaClass.simpleName}${e.message?.let { " — ${it.take(120)}" } ?: ""}")
                    null
                } ?: return@collect
                val (msg, inRoom) = opened
                // Only knocking and the host's answers travel under the code; anything
                // else sealed that way is from someone who wasn't let in.
                if (!inRoom && !Msg.inLobby(msg)) return@collect
                try {
                    if (hosting) hostHandle(event.pubkey, msg) else guestHandle(event.pubkey, msg)
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    JamLog.event("error", "handling a ${msg::class.simpleName} failed: ${e.javaClass.simpleName}${e.message?.let { " — ${it.take(120)}" } ?: ""}")
                    Log.w(TAG, "handling a room message failed", e)
                }
            }
        }
        // Signing is BigInteger work; keep it off the main thread, in order.
        // Not in [jobs]: it has to outlive stop() long enough to send the goodbye.
        CoroutineScope(Dispatchers.Default).launch {
            // The signing table and the room key, ready before the first message.
            Schnorr.warmUp()
            code.seal("")
            for (m in outbox) {
                // One message that fails to seal or send must never end the
                // sending: it's said and the next one goes out.
                try {
                    val text = Msg.encode(m)
                    // A guest not yet let in has no room key, and nothing to say in the room.
                    val content = if (Msg.inLobby(m)) code.seal(text) else roomKey?.seal(text) ?: continue
                    val event = NostrEvent.signed(key, Together.KIND, listOf(listOf("t", code.tag)), content)
                    if (!pool.publish(event)) {
                        Log.w(TAG, "no relay connected for ${m::class.simpleName}")
                        JamLog.event("relay", "no relay connected — a ${m::class.simpleName} was dropped")
                    }
                    // A chat line handed to any relay stops being a clock and
                    // becomes a tick (see [Room.sendingIds]); one that wasn't,
                    // stays a clock — that it never left is the truth of it.
                    if (m is Msg.Chat && m.id.isNotEmpty() && roomKey != null) update { r -> r.copy(sendingIds = r.sendingIds - m.id) }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    JamLog.event("error", "sending a ${m::class.simpleName} failed: ${e.javaClass.simpleName}${e.message?.let { " — ${it.take(120)}" } ?: ""}")
                    Log.w(TAG, "sending a room message failed", e)
                    if (m is Msg.Chat && m.id.isNotEmpty()) update { r -> r.copy(sendingIds = r.sendingIds - m.id) }
                }
            }
        }
        if (hosting) startHost() else startGuest()
        // "Held" (see [holdFor]) is said back in batches, not once a line, so a
        // fast chat doesn't trip the relays' meters.
        jobs += main.launch {
            while (true) {
                kotlinx.coroutines.delay(1_500)
                flushHolds()
            }
        }
    }

    fun stop(saying: Boolean) {
        JamLog.event("room", "leaving ${code.pretty}")
        // The room's last lines reach the disk now, not whenever something else happens.
        JamLog.flush()
        if (saying) send(if (hosting) Msg.End else Msg.Bye)
        // Left on purpose: the conversation is over for good, not paused.
        if (saying) chatLog?.clear()
        setRate(1f)
        main.launch {
            delay(600) // let the goodbye go out
            outbox.close()
            pool.close()
        }
        jobs.forEach { it.cancel() }
    }

    private fun send(m: Msg) {
        outbox.trySend(m)
    }

    private fun update(f: (Room) -> Room) {
        state.update { r -> if (r == null || r.code != code) r else f(r) }
    }

    private fun addChat(line: ChatLine) {
        // Every line is named, the system's own no less: the chat list is
        // keyed by these names (see [TogetherScreen]), and an unnamed line
        // would key by its place — where every line past [MAX_CHAT] shifts
        // the whole list's keys and, with them, every bubble's own state.
        // That shifting was the chat "reloading" under the reader's finger.
        val named = if (line.id.isEmpty()) line.copy(id = newLineId()) else line
        update { it.copy(chat = (it.chat + named).takeLast(MAX_CHAT)) }
        chatLog?.append(named)
    }

    private fun setRate(r: Float) {
        // Changes under half a percent aren't worth a call across to the player service.
        if (kotlin.math.abs(r - rate) < 0.005f && !(r == 1f && rate != 1f)) return
        rate = r
        player.setRate(r)
    }

    // ---------------- host ----------------

    private fun startHost() {
        update { it.copy(hostName = myName, members = memberList(), askToJoin = askToJoin, phase = if (pool.connected.value > 0) Phase.Live else Phase.Connecting) }
        addChat(ChatLine("", "Room open. Share the code so friends can join.", system = true))
        val p = player
        jobs += main.launch {
            combine(
                p.currentSong.map { it?.videoId }.distinctUntilChanged(),
                p.playWhenReady,
                p.isBuffering,
                p.queue.map { q -> q.map { it.videoId } },
                p.currentIndex,
            ) { a, b, c, d, e -> listOf(a, b, c, d, e) }.collectLatest {
                delay(40) // one message for a burst of changes
                sendState()
            }
        }
        // A seek goes out at once rather than waiting for the check below.
        jobs += main.launch { p.seeks.collect { sendState() } }
        jobs += main.launch {
            while (isActive) {
                delay(HOST_TICK_MS)
                val now = System.currentTimeMillis()
                val sent = lastSent
                val pos = p.currentPositionMs()
                // A seek shows up as the position jumping from where it should be.
                val jumped = sent != null && sent.track != null &&
                    kotlin.math.abs(pos - targetPosition(sent, now, 0)) > 2_000
                if (jumped || now - lastSentLocal > (if (p.playWhenReady.value) HEARTBEAT_MS else PAUSED_HEARTBEAT_MS)) sendState()
                // A stall that outlasts the grace is said at once, not at the next heartbeat.
                lastSent?.let { if (it.track != null && it.playing == p.playWhenReady.value && stalled(now)) sendState() }
                // What's playing and what's queued is what the DJ knows not to repeat.
                p.currentSong.value?.videoId?.let { id ->
                    synchronized(djKnown) { djKnown += id; while (djKnown.size > 600) djKnown.remove(djKnown.first()) }
                    if (djRecent.firstOrNull()?.videoId != id) { djRecent.add(0, p.currentSong.value!!); while (djRecent.size > 20) djRecent.removeAt(djRecent.size - 1) }
                }
                p.queue.value.forEach { q -> synchronized(djKnown) { djKnown += q.videoId } }
                // The queue is running dry and the host wants it kept full: the DJ fills it from what played last.
                if (dj.on && dj.fill && !djBusy && now >= djFillNotBefore && p.playWhenReady.value && p.currentSong.value != null && p.upNext.value.size <= 1) {
                    djBusy = true
                    djFillNotBefore = now + 60_000
                    JamLog.event("dj", "the queue is nearly empty (${p.upNext.value.size} to come): filling it")
                    main.launch {
                        try { djBrain.ask("", DJ_NAME, Msg.DjRequest("fill", "", DJ_FILL)) }
                        catch (e: Exception) { JamLog.event("error", "the DJ couldn't fill the queue: ${e.javaClass.simpleName}") }
                        djBusy = false
                    }
                }
                if (requests.values.removeAll { now - it.lastSeen > REQUEST_TIMEOUT_MS }) update { it.copy(requests = requestList()) }
                val gone = members.filterValues { now - it.lastSeen > memberTimeoutMs }
                if (gone.isNotEmpty()) {
                    gone.forEach { (id, m) -> members.remove(id); dropped[id] = m.name }
                    while (dropped.size > 50) dropped.remove(dropped.keys.first())
                    gone.values.forEach { addChat(ChatLine("", com.opentune.i18n.Tr.f("{0} left", it.name), system = true)) }
                    update { it.copy(members = memberList()) }
                }
            }
        }
    }

    private fun memberList() = listOf(Member(me, myName, host = true)) + members.map { (id, m) -> Member(id, m.name) }
    private fun requestList() = requests.map { (id, m) -> Member(id, m.name) }

    /** Hands [id] the room key, sealed so only their phone can open it. */
    private fun admit(id: String) {
        val wrapped = runCatching { roomKey?.wrapFor(key, id.hexToBytes()) }.getOrNull() ?: return
        send(Msg.Admit(id, wrapped, epoch, myName))
    }

    private fun letIn(id: String, name: String, now: Long) {
        requests.remove(id)
        members[id] = Member0(name, now)
        admit(id)
        addChat(ChatLine("", com.opentune.i18n.Tr.f("{0} joined", name), system = true))
        update { it.copy(members = memberList(), requests = requestList()) }
        sendState(full = true)
    }

    /** [id], dropped for silence, turned up again: back in, with the key and the state. */
    private fun rejoin(id: String, name: String, now: Long) {
        dropped.remove(id)
        requests.remove(id)
        members[id] = Member0(name, now)
        admit(id)
        addChat(ChatLine("", com.opentune.i18n.Tr.f("{0} is back", name), system = true))
        update { it.copy(members = memberList(), requests = requestList()) }
        sendState(full = true)
    }

    fun approve(id: String) {
        if (!hosting) return
        val r = requests[id] ?: return
        letIn(id, r.name, System.currentTimeMillis())
    }

    fun reject(id: String) {
        if (!hosting) return
        requests.remove(id) ?: return
        send(Msg.Deny(id, host = myName))
        update { it.copy(requests = requestList()) }
    }

    /**
     * Puts [id] out of the room. The room moves to a new key, handed to
     * everyone else, so the old one they hold opens nothing from now on.
     */
    fun remove(id: String) {
        if (!hosting) return
        val m = members.remove(id) ?: return
        roomKey = RoomKey.random(code.tag)
        epoch++
        send(Msg.Deny(id, removed = true, host = myName))
        members.keys.forEach(::admit)
        addChat(ChatLine("", com.opentune.i18n.Tr.f("{0} was removed", m.name), system = true))
        update { it.copy(members = memberList()) }
        sendState(full = true)
    }

    fun setAskToJoin(on: Boolean) {
        if (!hosting) return
        askToJoin = on
        update { it.copy(askToJoin = on) }
        // Nobody needs to wait any more: everyone knocking comes in.
        if (!on) requests.entries.toList().forEach { (id, r) -> letIn(id, r.name, System.currentTimeMillis()) }
    }

    /** Whether the host's player has been buffering for longer than [BUFFER_GRACE_MS]; keeps count of since when. */
    private fun stalled(now: Long): Boolean {
        if (!player.isBuffering.value) { bufferingSince = 0L; return false }
        if (bufferingSince == 0L) bufferingSince = now
        return now - bufferingSince > BUFFER_GRACE_MS
    }

    private fun sendState(full: Boolean = false) {
        val p = player
        val song = p.currentSong.value
        // What's playing says who put it there the same way the queue does
        // (see [addedBy]): nobody at all when it arrived on its own — a radio
        // rolling on from a song played alone.
        val track = song?.let { Track.of(it, addedBy[it.videoId]) }
        // The queue says who put a song there only when someone did: added by hand,
        // or picked to play now. What arrives on its own — the radio that follows a
        // song played alone — belongs to no one and says nothing.
        val upcoming = p.upNext.value.take(ROOM_QUEUE_SHOWN).mapNotNull { i ->
            p.queue.value.getOrNull(i)?.let { Track.of(it, addedBy[it.videoId]) }
        }
        // Who added what only matters while the song is queued — but a mark can
        // land a moment before the song does (the host's pick is noted on this
        // phone and queued over the service), so a short grace keeps it from
        // being pruned before the queue ever shows it.
        if (addedAt.isNotEmpty()) {
            val live = p.queue.value.mapTo(HashSet()) { it.videoId }
            song?.let { live += it.videoId }
            val now = System.currentTimeMillis()
            addedAt.keys.retainAll { it in live || now - (addedAt[it] ?: 0L) < ADDED_GRACE_MS }
            addedBy.keys.retainAll(addedAt.keys)
        }
        // The queue rides along only when it changed: a heartbeat repeating fifteen
        // titles and covers, every two seconds, is most of the room's traffic. A
        // [full] state — someone let in, rejoined or put out — carries it whatever
        // it is, for whoever has just arrived and missed the last one.
        val same = !full && upcoming == lastQueue
        lastQueue = upcoming
        val s = Msg.State(
            seq = ++seq,
            host = myName,
            track = track,
            private = song != null && track == null,
            playing = p.playWhenReady.value && !stalled(System.currentTimeMillis()),
            pos = p.currentPositionMs(),
            at = System.currentTimeMillis(),
            next = if (same) emptyList() else upcoming,
            nextSame = same,
            members = memberList(),
            open = open,
            dj = dj.takeIf { it.on },
        )
        val before = lastSent
        lastSent = s
        lastSentLocal = System.currentTimeMillis()
        // Said only when what the room hears changes, so the log follows the
        // music without a line for every two-second heartbeat.
        if (track?.id != before?.track?.id || s.playing != before?.playing) {
            val buffering = p.playWhenReady.value && !s.playing
            if (buffering != saidStalled) {
                saidStalled = buffering
                JamLog.event("sync", if (buffering) "the host's player has been stuck for over ${BUFFER_GRACE_MS / 1000} s: the room is told it's paused" else "the host's player went on: the room is told it's playing")
            }
            JamLog.event("room", "host: ${if (s.playing) "playing" else "paused"} ${track?.title ?: "nothing"}")
        }
        update { it.copy(track = track, hostPrivate = s.private, open = open, members = s.members, queue = upcoming, playing = s.playing, posMs = s.pos, posAt = s.at, dj = s.dj) }
        send(s)
    }

    /** The host's DJ settings (see [DjSettings]): said to the room at once. */
    fun setDj(settings: DjSettings) {
        if (!hosting) return
        dj = settings
        update { it.copy(dj = settings.takeIf { s -> s.on }) }
        JamLog.event("dj", if (settings.on) "the DJ is on (queue ${if (settings.queue) "yes" else "no"}, song ${if (settings.song) "yes" else "no"})" else "the DJ is off")
        sendState(full = true)
    }

    /**
     * Songs the DJ adds, as the DJ's: the same as anyone's add — at the end
     * of the queue, after what people asked for by hand — but saying the DJ
     * put them there, which the queue shows on each.
     */
    fun djAdd(songs: List<Song>) {
        if (!hosting) return
        songs.forEach { song ->
            val t = Track.of(song) ?: return@forEach
            t.station?.let(Radio::played)
            putAdded(t.id, DJ_NAME)
            player.addToQueue(t.toSong())
        }
        if (songs.isNotEmpty()) JamLog.event("dj", "the DJ added ${songs.size} song${if (songs.size == 1) "" else "s"} to the end of the queue")
    }

    /** A line of the DJ's, for the room: shown under «DJ» everywhere. */
    fun djLine(text: String) {
        if (!hosting) return
        addChat(ChatLine(DJ_NAME, text.take(2000), fromId = DJ_ID, id = newLineId(), dj = true))
        send(Msg.DjSay(text.take(2000), kind = "line"))
        JamLog.event("dj", "said to the room: ${text.take(80)}")
    }

    /** A line of the DJ's for [to] alone: the choices before a song, or why not. */
    fun djPrivate(to: String, text: String, kind: String = "notice", options: List<String> = emptyList()) {
        if (!hosting) return
        send(Msg.DjSay(text.take(2000), to = to, kind = kind, options = options))
        // The host asking itself never hears its own message back (its events are skipped),
        // so its private answer is said on this screen too, choices and all (see [guestHandle]).
        if (to == me) addChat(ChatLine(DJ_NAME, (text + options.mapIndexed { i, o -> "\n${i + 1}. $o" }.joinToString("")).take(2000), fromId = DJ_ID, id = newLineId(), dj = true))
        JamLog.event("dj", "said to ${members[to]?.name ?: "someone"} privately: ${text.take(80)}${if (options.isEmpty()) "" else " (${options.size} choices)"}")
    }

    private fun hostHandle(from: String, msg: Msg) {
        val now = System.currentTimeMillis()
        val p = player
        // Inside the room, only people let in are listened to. Someone dropped
        // for silence who still talks in the room never really left.
        if (!Msg.inLobby(msg) && from !in members) {
            val name = dropped[from] ?: return
            rejoin(from, name, now)
        }
        // Anything a guest sends shows it's still here, not just its check-ins.
        members[from]?.lastSeen = now
        when (msg) {
            is Msg.Hello -> {
                val name = msg.name.take(30)
                val member = members[from]
                when {
                    // In already, and knocking again: it missed the key or the state.
                    member != null -> { member.lastSeen = now; admit(from); sendState(full = true) }
                    from in dropped -> rejoin(from, name, now)
                    !askToJoin -> letIn(from, name, now)
                    else -> {
                        val known = requests[from]
                        if (known == null) {
                            requests[from] = Member0(name, now)
                            update { it.copy(requests = requestList()) }
                            notice(com.opentune.i18n.Tr.f("{0} wants to join", name))
                        } else known.lastSeen = now
                        send(Msg.Pending(from, myName))
                    }
                }
            }
            is Msg.Here -> members[from]?.lastSeen = now
            // A goodbye is signed by whoever leaves, so it can't be faked for someone else.
            Msg.Bye -> if (requests.remove(from) != null) update { it.copy(requests = requestList()) } else members.remove(from)?.let { m ->
                addChat(ChatLine("", com.opentune.i18n.Tr.f("{0} left", m.name), system = true))
                update { it.copy(members = memberList()) }
                sendState()
            }
            is Msg.Ping -> send(Msg.Pong(msg.c, now, from))
            is Msg.Ask -> {
                val who = members[from]?.name ?: "Someone"
                members[from]?.lastSeen = now
                if (msg.action == "add" || (msg.action == "now" && !open)) {
                    val t = msg.track ?: return
                    t.station?.let(Radio::played)
                    putAdded(t.id, who)
                    p.addToQueue(t.toSong())
                    JamLog.event("queue", "$who added \"${t.title}\" to the end of the queue")
                    addChat(ChatLine("", com.opentune.i18n.Tr.f("{0} added {1}", who, t.title), system = true))
                    return
                }
                if (msg.action == "now") {
                    // Guests may control playback: their pick starts for everyone.
                    val t = msg.track ?: return
                    t.station?.let(Radio::played)
                    putAdded(t.id, who)
                    p.playNow(t.toSong())
                    JamLog.event("queue", "$who played \"${t.title}\" now")
                    addChat(ChatLine("", com.opentune.i18n.Tr.f("{0} played {1}", who, t.title), system = true))
                    return
                }
                if (!open) return
                when (msg.action) {
                    "play" -> p.play()
                    "pause" -> p.pause()
                    "seek" -> p.seekTo(msg.pos)
                    "next" -> { p.skipNext(); JamLog.event("queue", "$who skipped to the next song") }
                    "prev" -> p.skipPrevious()
                    "move" -> hostMove(msg.pos.toInt(), msg.to, who)
                    "remove" -> msg.track?.let { hostRemove(it, who) }
                }
            }
            is Msg.Chat -> {
                typing(from, false)
                JamLog.event("chat", "came in from ${members[from]?.name ?: "someone"}: " + listOfNotNull("text ${msg.text.length}", msg.sticker?.let { "sticker ${it.length / 1024}KB" }, msg.gif?.let { "gif link" }).joinToString(" + ") + ", line ${msg.id}")
                addChat(ChatLine(members[from]?.name ?: "Someone", msg.text.take(2000), fromId = from, id = msg.id, sticker = msg.sticker, gif = msg.gif, reply = msg.reply))
                // Held is half of "arrived": said back batched (see [holdFor]),
                // so its sender can tick it as landed on a screen.
                if (msg.id.isNotEmpty()) holdFor.add(msg.id)
            }
            is Msg.Typing -> typing(from, msg.on)
            is Msg.Voice -> voiceIn(from, msg)
            is Msg.Read -> readIn(msg.ids)
            is Msg.React -> reactIn(from, msg, members[from]?.name ?: "Someone")
            is Msg.Ack -> {
                val held = msg.ids.filter { id -> id.isNotEmpty() && state.value?.chat?.any { it.mine && it.id == id } == true }
                if (held.isNotEmpty()) update { r -> r.copy(ackedIds = r.ackedIds + held) }
                JamLog.event("read", "${members[from]?.name ?: "someone"} holds ${held.size} of this phone's lines")
            }
            // A command's request: the host's alone, never said to the room (see [DjBrain]).
            is Msg.DjRequest -> handleDjRequest(from, members[from]?.name ?: "Someone", msg)
            else -> Unit
        }
    }

    /**
     * A command's request for the DJ (see [DjBrain]): from a guest, or from the host itself —
     * its own messages never come back from the relays (see [start]), so [say] hands its
     * requests straight here. Answered by the host alone, never said to the room.
     */
    private fun handleDjRequest(from: String, who: String, msg: Msg.DjRequest) {
        JamLog.event("dj", who + " asked by command: " + msg.action + (if (msg.count > 1) " x" + msg.count else "") + " '" + msg.text.take(80) + "'")
        if (!dj.on || (if (msg.action == "queue") !dj.queue else !dj.song)) {
            JamLog.event("dj", "the DJ isn't taking '" + msg.action + "' in this room: said so to " + who)
            djPrivate(from, com.opentune.i18n.Tr.t("The DJ isn't taking that request in this room"))
        } else {
            // One ask at a time: the catalogue is asked off the main thread, and the answer goes back to the asker.
            main.launch {
                try {
                    djBrain.ask(from, who, msg)
                    JamLog.event("dj", "the DJ answered " + who + ": '" + msg.text.take(60) + "'")
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                    JamLog.event("error", "the DJ couldn't answer $who: ${e.javaClass.simpleName}${e.message?.let { " — ${it.take(120)}" } ?: ""}")
                    djPrivate(from, com.opentune.i18n.Tr.t("The DJ couldn't look that up just now. Try again in a moment."))
                }
            }
        }
    }

    /**
     * Moves the room's queue entry at [from] to [to] (both places among the
     * songs to come, as the queue is shown), on the host, said as [who] in the
     * chat. Room places are the upcoming list's indices, which is what the
     * room's queue screen shows.
     */
    private fun hostMove(from: Int, to: Int, who: String) {
        val p = player
        val order = p.upNext.value
        if (from !in order.indices || to !in order.indices || from == to) return
        val queueFrom = order[from]
        val title = p.queue.value.getOrNull(queueFrom)?.title ?: return
        // The player's own move takes the index of the song and the index of the
        // one it lands on, which is what the queue's own drag hands it (see
        // queueDragMove); room places are those same places as shown.
        p.moveQueueItem(queueFrom, order[to])
        JamLog.event("queue", "$who moved \"$title\" from place ${from + 1} to ${to + 1}")
        addChat(ChatLine("", com.opentune.i18n.Tr.f("{0} moved {1}", who, title), system = true))
    }

    /** Takes [track] out of the room's queue, on the host, said as [who] in the chat. */
    private fun hostRemove(track: Track, who: String) {
        val p = player
        val at = p.upNext.value.firstOrNull { i -> p.queue.value.getOrNull(i)?.videoId == track.id } ?: return
        addedAt.remove(track.id); addedBy.remove(track.id)
        p.removeQueueItem(at)
        JamLog.event("queue", "$who removed \"${track.title}\" from the queue")
        addChat(ChatLine("", com.opentune.i18n.Tr.f("{0} removed {1}", who, track.title), system = true))
    }

    /** Moves the room's queue entry at [from] to [to], from the queue screen: the host does it, a guest asks. */
    fun queueMove(from: Int, to: Int) {
        if (hosting) hostMove(from, to, myName)
        else if (state.value?.open == true) send(Msg.Ask("move", pos = from.toLong(), to = to))
    }

    /** Takes [track] out of the room's queue, from the queue screen: the host does it, a guest asks. */
    fun queueRemove(track: Track) {
        if (hosting) hostRemove(track, myName)
        else if (state.value?.open == true) send(Msg.Ask("remove", track = track))
    }

    /** Notes [who] as the one who put [id] in the queue, fresh from now (see [ADDED_GRACE_MS]). */
    private fun putAdded(id: String, who: String) {
        addedBy[id] = who
        addedAt[id] = System.currentTimeMillis()
    }

    /** The host's own add, from its song menus, kept with the room's own attribution. */
    fun hostAdd(song: Song) {
        putAdded(song.videoId, myName)
        player.addToQueue(song)
    }

    /** The host's own play-next: [song] comes after what's playing, and says it was them. */
    fun hostAddNext(song: Song) {
        putAdded(song.videoId, myName)
        player.playNext(song)
    }

    /**
     * The host's own pick, played on this phone (an album, a playlist): the
     * songs queue here as the host's doing, each of them saying so.
     */
    fun markMine(songs: List<Song>) {
        if (!hosting) return
        songs.forEach { putAdded(it.videoId, myName) }
    }

    /** Says this phone's writer is writing, or has stopped; shown to everyone as a sign under the chat. */
    fun type(on: Boolean) {
        if (roomKey == null) return
        send(Msg.Typing(on))
    }

    // ---- who's writing ----

    private val typingSeen = mutableMapOf<String, Long>()

    /** Who's writing now, by member id; a sign gone quiet for a few seconds has stopped. */
    private fun typing(from: String, on: Boolean) {
        if (on) {
            val at = System.currentTimeMillis()
            typingSeen[from] = at
            update { if (from in it.typing) it else it.copy(typing = it.typing + from) }
            main.launch {
                delay(TYPING_QUIET_MS)
                if (typingSeen[from] == at) typing(from, false)
            }
        } else {
            typingSeen.remove(from)
            update { it.copy(typing = it.typing - from) }
        }
    }

    fun setOpen(on: Boolean) {
        if (!hosting) return
        open = on
        update { it.copy(open = on) }
        sendState()
    }

    // ---------------- guest ----------------

    private fun startGuest() {
        update { it.copy(phase = Phase.Connecting) }
        jobs += main.launch {
            // Knock until the host lists this phone among the members, then
            // check in now and then. Hearing from the host isn't enough: the
            // host's state can arrive before the host has heard our hello.
            // Knocking starts again whenever the host's list leaves this phone
            // out (it stopped hearing us) or the host goes quiet.
            var lastHere = 0L
            var knockWait = KNOCK_MS
            while (isActive) {
                val now = System.currentTimeMillis()
                val listed = roomKey != null && last?.members?.any { it.id == me } == true
                val lost = state.value?.phase == Phase.LostHost
                if (pool.connected.value > 0) {
                    if (!listed || lost) {
                        send(Msg.Hello(myName))
                        // Knocking again and again as fast as before only adds to what
                        // the relays are already refusing; each try waits longer.
                        knockWait = (knockWait * 2).coerceAtMost(KNOCK_MAX_MS)
                    } else {
                        knockWait = KNOCK_MS
                        if (now - lastHere >= hereMs) { send(Msg.Here(myName)); lastHere = now }
                    }
                }
                delay(if (listed && !lost) minOf(2_000L, hereMs) else knockWait)
            }
        }
        jobs += main.launch {
            while (isActive && hostKey == null) delay(100)
            // A quick burst first, keeping the fastest round trip, so the
            // clock gap is known well within a second or two of joining.
            repeat(6) {
                send(Msg.Ping(System.currentTimeMillis()))
                delay(300)
            }
            while (isActive) {
                delay(15_000)
                send(Msg.Ping(System.currentTimeMillis()))
            }
        }
        jobs += main.launch {
            while (isActive) {
                delay(SYNC_TICK_MS)
                val r = state.value ?: continue
                if (r.phase == Phase.Live && System.currentTimeMillis() - lastAt > HOST_TIMEOUT_MS) {
                    update { it.copy(phase = Phase.LostHost) }
                    // What the room looked like when the host went quiet: how long since its
                    // last word, which state that was, and how many relays were carrying the room.
                    val silent = (System.currentTimeMillis() - lastAt) / 1000
                    JamLog.event("room", "lost touch with the host (${silent}s without a word; last state #${last?.seq}, '${last?.track?.title ?: "nothing"}'; ${pool.connected.value} relays connected)")
                    notice("Lost touch with the host")
                    setRate(1f)
                }
                // A guest that drifts out of step is put back by the host's state;
                // if putting it back throws, the room must keep being listened to.
                if (r.phase == Phase.Live) try {
                    last?.let { follow(it, fresh = false) }
                } catch (e: Exception) {
                    JamLog.event("error", "following the host failed: ${e.javaClass.simpleName}${e.message?.let { " — ${it.take(120)}" } ?: ""}")
                }
            }
        }
    }

    private fun guestHandle(from: String, msg: Msg) {
        val now = System.currentTimeMillis()
        when (msg) {
            is Msg.Pending -> if (msg.to == me && roomKey == null && (hostKey == null || from == hostKey)) {
                hostKey = from
                update { it.copy(phase = Phase.Waiting, hostName = msg.host) }
            }
            is Msg.Admit -> if (msg.to == me && (hostKey == null || from == hostKey) && msg.epoch >= epoch) {
                val k = runCatching { RoomKey.unwrap(msg.key, key, from.hexToBytes(), code.tag) }.getOrNull() ?: return
                hostKey = from
                roomKey = k
                epoch = msg.epoch
                update { if (it.phase == Phase.Waiting || it.phase == Phase.Connecting) it.copy(phase = Phase.FindingHost, hostName = msg.host) else it }
            }
            is Msg.Deny -> if (msg.to == me && (hostKey == null || from == hostKey)) {
                val host = msg.host.ifBlank { state.value?.hostName ?: "The host" }
                update { it.copy(phase = Phase.Ended, endedReason = if (msg.removed) com.opentune.i18n.Tr.f("{0} removed you from the room", host) else com.opentune.i18n.Tr.f("{0} didn't let you in", host)) }
                stop(saying = false)
            }
            is Msg.State -> {
                if (hostKey == null) hostKey = from
                if (from != hostKey) return
                if ((last?.seq ?: -1) >= msg.seq) return
                // A heartbeat that left the queue out carries the last state's queue.
                val s = if (msg.nextSame) msg.copy(next = last?.next ?: emptyList()) else msg
                val first = last == null
                if (first) JamLog.event("room", "the host answered: ${s.host}, ${s.members.size} in, ${s.next.size} queued")
                else if (state.value?.phase == Phase.LostHost) JamLog.event("room", "the host is back: state #${s.seq}, ${s.members.size} in")
                val before = last?.members?.map { it.id }?.toSet()
                // What the host told the room about playing, on the same song: a pause it didn't mean shows here.
                last?.takeIf { it.track?.id == s.track?.id && it.playing != s.playing }?.let {
                    JamLog.event("sync", "the host said ${if (s.playing) "play" else "pause"} (state #${s.seq})")
                }
                last = s
                lastAt = now
                update {
                    it.copy(
                        phase = Phase.Live, hostName = s.host, members = withMe(s.members), open = s.open,
                        track = s.track, hostPrivate = s.private, queue = s.next,
                        // Where the room is: said on the local clock (see [Room.nowMs]),
                        // so the panel's own reading of it needs no clock talk.
                        playing = s.playing, posMs = s.pos, posAt = s.at - offset,
                        dj = s.dj,
                    )
                }
                if (first) addChat(ChatLine("", com.opentune.i18n.Tr.f("You joined {0}'s room", s.host), system = true))
                else if (before != null) {
                    // Comings and goings, from the host's list of who's in.
                    s.members.filter { it.id !in before && it.id != me }.forEach { addChat(ChatLine("", com.opentune.i18n.Tr.f("{0} joined", it.name), system = true)) }
                    val now2 = s.members.map { it.id }.toSet()
                    state.value?.members?.filter { it.id in before && it.id !in now2 && it.id != me }?.forEach { addChat(ChatLine("", com.opentune.i18n.Tr.f("{0} left", it.name), system = true)) }
                }
                follow(s, fresh = true)
            }
            Msg.End -> if (from == hostKey) {
                update { it.copy(phase = Phase.Ended, endedReason = com.opentune.i18n.Tr.f("{0} ended the room", it.hostName ?: com.opentune.i18n.Tr.t("The host"))) }
                stop(saying = false)
            }
            is Msg.Pong -> if (from == hostKey && msg.to == me) {
                val rtt = now - msg.c
                // The first Pong sets both clocks and the round trip; the rest only better
                // them (a faster answer, or one that tops the best by no more than its
                // own jitter). Without the first-Pong case the best round trip, at its
                // start-up value, overflowed and NO Pong was ever taken: the clock gap
                // stayed at zero and a guest whose clock differed from the host's was
                // seeked back into line every few seconds, over and over.
                if (rtt in 0..10_000 && (bestRtt == Long.MAX_VALUE || rtt <= bestRtt + 50)) {
                    if (bestRtt == Long.MAX_VALUE && offset == 0L && rtt > 0) {
                        val learned = clockOffset(msg.c, msg.h, now)
                        if (learned != 0L) JamLog.event("sync", "the host's clock is ${if (learned > 0) "ahead of" else "behind"} ours by ${kotlin.math.abs(learned)} ms (round trip $rtt ms)")
                    }
                    bestRtt = minOf(bestRtt, rtt)
                    offset = clockOffset(msg.c, msg.h, now)
                }
            }
            is Msg.Chat -> {
                typing(from, false)
                JamLog.event("chat", "came in from ${nameOf(from)}: " + listOfNotNull("text ${msg.text.length}", msg.sticker?.let { "sticker ${it.length / 1024}KB" }, msg.gif?.let { "gif link" }).joinToString(" + ") + ", line ${msg.id}")
                addChat(ChatLine(nameOf(from), msg.text.take(2000), fromId = from, id = msg.id, sticker = msg.sticker, gif = msg.gif, reply = msg.reply))
                // Held is half of "arrived": said back batched (see [holdFor]),
                // so its sender can tick it as landed on a screen.
                if (msg.id.isNotEmpty()) holdFor.add(msg.id)
            }
            is Msg.Typing -> typing(from, msg.on)
            is Msg.Voice -> voiceIn(from, msg)
            is Msg.Read -> readIn(msg.ids)
            is Msg.React -> reactIn(from, msg, nameOf(from))
            // The DJ's lines: the room's, or this phone's alone (see [Msg.DjSay]).
            is Msg.DjSay -> if (msg.to.isEmpty() || msg.to == me) {
                JamLog.event("dj", (if (msg.to.isEmpty()) "the DJ said to the room: " else "the DJ said to me: ") + msg.text.take(120) + if (msg.options.isEmpty()) "" else " (${msg.options.size} choices)")
                // The choices are the line's own body: without them "answer /cancion and the
                // number" told the asker to pick from a list it never saw.
                val whole = msg.text + msg.options.mapIndexed { i, o -> "\n${i + 1}. $o" }.joinToString("")
                addChat(ChatLine(DJ_NAME, whole.take(2000), fromId = DJ_ID, id = newLineId(), dj = true))
            }
            is Msg.Ack -> {
                val held = msg.ids.filter { id -> id.isNotEmpty() && state.value?.chat?.any { it.mine && it.id == id } == true }
                if (held.isNotEmpty()) update { r -> r.copy(ackedIds = r.ackedIds + held) }
                JamLog.event("read", "${nameOf(from)} holds ${held.size} of this phone's lines")
            }
            else -> Unit
        }
    }

    /** The host's member list, with this phone in it even before the host has heard it arrive. */
    private fun withMe(members: List<Member>) =
        if (members.any { it.id == me }) members else members + Member(me, myName)

    /**
     * Brings this phone in line with the host's [s]: the same song, playing
     * or not, and the same spot. Run on each state and every [SYNC_TICK_MS].
     * A big gap is a seek, aimed [seekLead] ahead so it lands in step; a
     * small one is closed by playing a touch faster or slower.
     */
    private fun follow(s: Msg.State, fresh: Boolean) {
        val p = player
        if (!p.connected.value) return
        val now = System.currentTimeMillis()
        if (now < localUntil) {
            // Our own button got here first; wait for the host to agree.
            if (agrees(s, now)) localUntil = 0 else return
        }
        val track = s.track
        if (track == null) {
            setRate(1f)
            if (s.private && p.playWhenReady.value && !holding) p.pause()
            return
        }
        val target = targetPosition(s, now, offset)
        val current = p.currentSong.value?.videoId
        if (current != track.id) {
            if (!fresh && now < settleUntil) return
            track.station?.let(Radio::played)
            s.next.forEach { t -> t.station?.let(Radio::played) }
            setRate(1f)
            val start = if (s.playing) target + seekLead else target
            val index = p.queue.value.indexOfFirst { it.videoId == track.id }
            if (index >= 0) p.seekToItem(index, start)
            else p.playAll(listOf(track.toSong()) + s.next.map { it.toSong() }, 0, false, "Listening together", start)
            gapTicks = 0
            afterSeekGap = null
            learningGap = false
            settleUntil = now + SETTLE_MS
            measureSeek = s.playing
            if (!s.playing || holding) p.pause() else p.play()
            return
        }
        // Same song: keep what comes next the same, so the next song starts in step too.
        val after = p.upNext.value.mapNotNull { p.queue.value.getOrNull(it)?.videoId }
        if (fresh && after.take(s.next.size) != s.next.map { it.id }) p.replaceUpcoming(s.next.map { it.toSong() })
        if (holding) {
            setRate(1f)
            return
        }
        if (s.playing) {
            if (!p.playWhenReady.value) p.play()
            if (p.isBuffering.value || now < settleUntil) return
            val drift = p.currentPositionMs() - target
            if (measureSeek) {
                // Where the last seek landed says how much lead the next one needs.
                measureSeek = false
                seekLead = (seekLead - drift).coerceIn(0L, 3_000L)
            }
            // What our last seek left behind, learned on the first check after it settles —
            // whichever way the gap then lands. A seek that didn't move the gap is chasing
            // a reading, and the next one has to know it before it cuts the song again.
            if (learningGap) { afterSeekGap = drift; learningGap = false }
            val gap = kotlin.math.abs(drift)
            gapTicks = if (gap > DRIFT_MS) gapTicks + 1 else 0
            when {
                gap > DRIFT_MS -> {
                    setRate(1f)
                    // Once a seek has settled, its leftover gap is remembered. A gap that
                    // didn't move isn't the song's — it's the clocks' or the position read's —
                    // and seeking again would only cut the song every few seconds. Hold for
                    // [SEEK_HOLD_MS], saying so once, and let the nudge do what it can; a gap
                    // that moves (a real drift) is seeked as ever.
                    val leftover = afterSeekGap
                    if (leftover != null && kotlin.math.abs(gap - leftover) < 250) {
                        if (now - lastSeekAt < SEEK_HOLD_MS) return
                        JamLog.event("sync", "seeking didn't move the gap (${drift} ms): holding off ${SEEK_HOLD_MS / 1000} s — it's the clocks or the reading")
                        lastSeekAt = now
                        return
                    }
                    afterSeekGap = null
                    // A seek is heard as a cut, so it takes a gap on two checks running and a
                    // while since the last one: one reading off isn't worth stopping the song for.
                    if (gapTicks >= 2 && now - lastSeekAt >= SEEK_GAP_MS) {
                        JamLog.event("sync", "seeking to close a gap: $drift ms off (target $target, at ${p.currentPositionMs()}), clock gap $offset ms, best round trip ${if (bestRtt == Long.MAX_VALUE) "none" else "$bestRtt ms"}")
                        p.seekTo(target + seekLead)
                        settleUntil = now + SETTLE_MS
                        lastSeekAt = now
                        measureSeek = true
                        learningGap = true
                    }
                }
                kotlin.math.abs(drift) > IN_STEP_MS -> setRate(1f - MAX_NUDGE * (drift / NUDGE_FULL_MS).coerceIn(-1f, 1f))
                else -> setRate(1f)
            }
        } else {
            setRate(1f)
            if (p.playWhenReady.value) p.pause()
            // Paused, a seek can't be heard, so line up exactly.
            if (kotlin.math.abs(p.currentPositionMs() - s.pos) > 100) p.seekTo(s.pos)
        }
    }

    /** Whether the host's [s] has caught up with what this phone is doing after a button press here. */
    private fun agrees(s: Msg.State, now: Long): Boolean {
        val p = player
        return s.track?.id == p.currentSong.value?.videoId &&
            s.playing == p.playWhenReady.value &&
            kotlin.math.abs(targetPosition(s, now, offset) - p.currentPositionMs()) < 1_500
    }

    fun intercept(control: Control): Boolean {
        if (hosting) return false
        val r = state.value ?: return false
        if (r.phase != Phase.Live) return false
        if (r.open) {
            // Done here at once, so the button answers like it does alone,
            // and asked of the host, who does it for everyone.
            val p = player
            val ask = when (control) {
                Control.PlayPause -> if (p.playWhenReady.value) { p.pause(); Msg.Ask("pause") } else { p.play(); Msg.Ask("play") }
                Control.Next -> { p.skipNext(); Msg.Ask("next") }
                Control.Previous -> { p.skipPrevious(); Msg.Ask("prev") }
                is Control.Seek -> { p.seekTo(control.positionMs); Msg.Ask("seek", control.positionMs) }
            }
            setRate(1f)
            localUntil = System.currentTimeMillis() + LOCAL_MS
            send(ask)
            return true
        }
        when (control) {
            Control.PlayPause -> {
                // Without control, play/pause is just for you; the room plays on.
                holding = !holding
                update { it.copy(holding = holding) }
                if (holding) {
                    player.pause()
                    notice("Paused for you. The room keeps playing.")
                } else {
                    settleUntil = 0
                    last?.let { follow(it, fresh = true) }
                }
            }
            else -> notice(com.opentune.i18n.Tr.f("Only {0} can change the song", r.hostName ?: com.opentune.i18n.Tr.t("the host")))
        }
        return true
    }

    /**
     * A song picked on this phone. A guest's goes into the room's queue, or,
     * with [now] and the host letting guests control playback, starts for
     * everyone.
     */
    fun suggest(song: Song, now: Boolean = false): Boolean {
        val t = Track.of(song)
        if (t == null) {
            notice("Songs from your phone can't be shared to the room")
            return true
        }
        if (hosting) {
            hostAdd(song)
            return true
        }
        val r = state.value ?: return false
        if (r.phase != Phase.Live) return false
        when {
            now && r.open -> {
                send(Msg.Ask("now", track = t))
                notice(com.opentune.i18n.Tr.f("Playing \"{0}\" for everyone", song.title))
            }
            now -> {
                send(Msg.Ask("add", track = t))
                notice(com.opentune.i18n.Tr.f("Added \"{0}\" to the queue. {1} hasn't let guests control playback", song.title, r.hostName ?: com.opentune.i18n.Tr.t("The host")))
            }
            else -> {
                send(Msg.Ask("add", track = t))
                notice(com.opentune.i18n.Tr.f("Sent \"{0}\" to the room", song.title))
            }
        }
        return true
    }

    /**
     * A song picked to come next: the host's own play-next, done here and
     * marked as its own; a guest's goes into the room's queue like any add.
     * False when the song can't be shared and the caller should play it here.
     */
    fun suggestNext(song: Song): Boolean {
        if (hosting) {
            if (Track.of(song)?.id != song.videoId) return false
            hostAddNext(song)
            return true
        }
        return suggest(song)
    }

    /**
     * Says [text], or a [sticker] as sent (see [Together]'s pack) or a GIF by
     * [gif] URL, alone or with it; [reply] names the line it answers, dragged
     * out of on the sending phone. The line starts as a clock (see
     * [Room.sendingIds]) and turns to a tick the moment any relay takes it.
     */
    fun say(text: String, sticker: String? = null, gif: String? = null, reply: Msg.Reply? = null) {
        // Two thousand characters: a message a person actually writes, said
        // whole — the old three-hundred cap cut real stories in half.
        val t = text.trim().take(2000)
        if (t.isEmpty() && sticker == null && gif == null) return
        if (roomKey == null) { notice("You can chat once you're let in"); return }
        // A message that begins with "/" or "@" is read as a command (see
        // [DjCommands]): one that's real stays here or goes to the host alone;
        // one that isn't is the plain text it always was.
        if (sticker == null && gif == null && reply == null) when (val cmd = DjCommands.parse(t, state.value?.dj, hosting)) {
            is DjCommands.Parsed.Local -> {
                JamLog.event("dj", "a command answered here: " + t.take(40))
                cmd.lines.forEach { addChat(ChatLine("", it, system = true)) }
                return
            }
            is DjCommands.Parsed.Request -> {
                val id = newLineId()
                val what = if (cmd.action == "queue") com.opentune.i18n.Tr.f("{0} songs like: {1}", cmd.count, cmd.text) else cmd.text
                addChat(ChatLine(myName, com.opentune.i18n.Tr.f("Asked the DJ for {0}", what), mine = true, fromId = me, id = id))
                JamLog.event("dj", "asking the DJ by command: " + cmd.action + " '" + what + "', line " + id)
                // The host's own message never comes back from the relays, so its request goes to the DJ directly.
                if (hosting) handleDjRequest(me, myName, Msg.DjRequest(cmd.action, cmd.text, cmd.count, id))
                else send(Msg.DjRequest(cmd.action, cmd.text, cmd.count, id))
                return
            }
            DjCommands.Parsed.Plain -> Unit
        }
        val id = newLineId()
        JamLog.event(
            "chat",
            "sending " + listOfNotNull(
                "text ${t.length}",
                sticker?.let { "sticker ${it.length / 1024}KB" },
                gif?.let { "gif link" },
                reply?.let { "answer to ${it.id}" },
            ).joinToString(" + ") + ", line $id",
        )
        send(Msg.Chat(t, sticker, gif, id, reply))
        update { it.copy(sendingIds = it.sendingIds + id) }
        addChat(ChatLine(myName, t, mine = true, fromId = me, id = id, sticker = sticker, gif = gif, reply = reply))
    }

    /** A chat line's own name: short, unique while it matters, and never a message by itself. */
    private fun newLineId() = java.util.UUID.randomUUID().toString().take(8)

    // ---------------- reactions ----------------

    /** The emoji set on each line, by whose phone: line id → sender id → (emoji, name at the time). */
    private val reacts = HashMap<String, HashMap<String, Pair<String, String>>>()

    /**
     * Sets [emoji] on the chat line [id] — or takes this phone's own off,
     * when it's the same one already there (a toggle, the way WhatsApp's
     * heart works). Ours is shown at once; theirs on arrival.
     */
    fun react(id: String, emoji: String) {
        if (roomKey == null) return
        val mine = synchronized(reacts) { reacts[id]?.get(me)?.first }
        val take = if (mine == emoji) "" else emoji
        send(Msg.React(id, take))
        reactIn(me, Msg.React(id, take), myName)
        JamLog.event("chat", "reacted $take on line $id")
    }

    /** A reaction arrived: kept on its line (an empty [msg.emoji] takes the sender's back off), shown as it stands. */
    private fun reactIn(from: String, msg: Msg.React, name: String) {
        val r = state.value ?: return
        if (r.chat.none { it.id == msg.id }) return
        synchronized(reacts) {
            val line = reacts.getOrPut(msg.id) { HashMap() }
            if (msg.emoji.isEmpty()) line.remove(from) else line[from] = msg.emoji to name
        }
        pushReactions()
    }

    /** The reactions as the room shows them: one entry per emoji per line, with who set it and whether this phone did. */
    private fun pushReactions() {
        val r = state.value ?: return
        val shown = r.chat.mapTo(HashSet()) { it.id }
        val out = HashMap<String, List<Together.Reaction>>()
        synchronized(reacts) {
            reacts.forEach { (lineId, by) ->
                if (lineId in shown && by.isNotEmpty()) {
                    out[lineId] = by.entries.groupBy({ it.value.first }).map { (emoji, people) ->
                        Together.Reaction(emoji, people.joinToString(", ") { it.value.second }, people.any { it.key == me })
                    }.sortedBy { it.emoji }
                }
            }
        }
        update { it.copy(reactions = out) }
    }

    /**
     * The chat is on screen: everyone whose lines this phone can see is told,
     * so their senders tick them as read (see [Msg.Read]). Each line is
     * named once; nothing is said again about what's already been said —
     * unless [force], which says it all again: a moment with no relay
     * connected drops what it was carrying (see the outbox), and the ticks a
     * lost read owed still have to land. What's said is also remembered in
     * the room itself, so anywhere the chat is carried, unread can be told
     * from read.
     */
    fun readChat(force: Boolean = false) {
        val r = state.value ?: return
        val ids = r.chat.filter { !it.mine && !it.system && it.id.isNotEmpty() && (force || it.id !in acked) }.map { it.id }
        if (ids.isEmpty() || roomKey == null) return
        ids.forEach { acked.add(it) }
        update { it.copy(readMine = it.readMine + ids) }
        JamLog.event("read", "told the room $ids were seen${if (force) " (again, after a drop)" else ""}")
        send(Msg.Read(ids))
    }

    /** The lines this phone has already told the room it read: see [readChat]. */
    private val acked = HashSet<String>()

    /**
     * Others' lines this phone holds and hasn't said so yet (see [Msg.Ack]):
     * said back in one batch a moment later, so a chat arriving fast doesn't
     * say "held" once per line — the room's events are metered (see the
     * relays' "60/60s").
     */
    private val holdFor = HashSet<String>()
    private fun flushHolds() {
        if (holdFor.isEmpty() || roomKey == null) return
        val ids = ArrayList<String>(holdFor)
        holdFor.clear()
        send(Msg.Ack(ids))
        JamLog.event("read", "told the room we hold ${ids.size} lines")
    }

    /** Our own lines [ids], said to have been on someone's screen: ticked as
     * read (see [Msg.Read]), and kept, so a restart doesn't un-read them. */
    private fun readIn(ids: List<String>) {
        if (ids.isEmpty()) return
        val mine = state.value?.chat?.filter { it.mine }?.map { it.id }?.toSet() ?: return
        val seen = ids.filter { it in mine }
        if (seen.isEmpty()) return
        update { r -> r.copy(seenIds = (r.seenIds + seen).filter { id -> r.chat.any { it.mine && it.id == id } }.toSet()) }
        chatLog?.seen(seen)
        JamLog.event("read", "${seen.size} of mine seen on someone's screen (${state.value?.seenIds?.size ?: 0} total)")
    }

    private fun nameOf(id: String): String =
        if (hosting) members[id]?.name ?: "Someone" else state.value?.members?.firstOrNull { it.id == id }?.name ?: "Someone"

    // ---------------- voice ----------------

    /** A clip coming in, piece by piece; pieces can arrive out of order. */
    private class Incoming(val live: Boolean) {
        var cfg: ByteArray? = null
        val parts = java.util.TreeMap<Int, List<ByteArray>>()
        var lastSeq: Int? = null
        var ms = 0L
        /** For talk: the next piece to hand on to be heard. */
        var played = 0
        val complete get() = lastSeq != null && parts.size == lastSeq!! + 1
        fun frames() = parts.values.flatten()
    }

    private val incoming = mutableMapOf<String, Incoming>()

    private fun voiceIn(from: String, v: Msg.Voice) {
        val frames = runCatching { VoiceFrames.unpack(java.util.Base64.getDecoder().decode(v.data)) }.getOrNull() ?: return
        val clipId = "$from/${v.id}"
        if (incoming.size > 32) incoming.keys.take(incoming.size - 32).forEach(incoming::remove)
        val c = incoming.getOrPut(clipId) { Incoming(v.live) }
        if (v.seq in c.parts) return
        v.cfg?.let { c.cfg = runCatching { java.util.Base64.getDecoder().decode(it) }.getOrNull() }
        c.parts[v.seq] = frames
        if (v.last) c.lastSeq = v.seq
        c.ms = maxOf(c.ms, v.ms)
        val cfg = c.cfg
        if (c.live && cfg != null) {
            // Talk is heard as it comes, in order; if hearing a piece throws,
            // it's said and the pieces after it still go out.
            try {
                while (c.parts.containsKey(c.played)) {
                    val done = c.lastSeq == c.played
                    talkSink.talk(clipId, from, cfg, c.parts.getValue(c.played), done)
                    c.played++
                }
            } catch (e: Exception) {
                JamLog.event("error", "playing incoming talk failed: ${e.javaClass.simpleName}${e.message?.let { " — ${it.take(120)}" } ?: ""}")
            }
        }
        if (c.live) {
            // Talk is only heard, as it happens; it doesn't stay in the chat.
            talking(from, !c.complete)
            if (c.complete) incoming.remove(clipId)
        } else if (c.complete) {
            showClip(clipId, nameOf(from), from, c.cfg, c.frames(), c.ms, complete = true, live = false, mine = false)
        }
    }

    private val talkSeen = mutableMapOf<String, Long>()

    /** Who's talking now, by member id, for the room screen; a talker gone quiet for a few seconds has stopped. */
    private fun talking(from: String, on: Boolean) {
        if (on) {
            val at = System.currentTimeMillis()
            talkSeen[from] = at
            update { if (from in it.talking) it else it.copy(talking = it.talking + from) }
            main.launch {
                delay(TALK_QUIET_MS)
                if (talkSeen[from] == at) talking(from, false)
            }
        } else {
            talkSeen.remove(from)
            update { it.copy(talking = it.talking - from) }
        }
    }

    private fun showClip(id: String, name: String, from: String, cfg: ByteArray?, frames: List<ByteArray>, ms: Long, complete: Boolean, live: Boolean, mine: Boolean) {
        val clip = Together.VoiceClip(id, cfg, frames, ms, complete, live)
        update { r ->
            val i = r.chat.indexOfFirst { it.voice?.id == id }
            // A voice line is named by its clip, so it can be ticked as read
            // like any line (see [Msg.Read]).
            val line = ChatLine(name, "", mine = mine, fromId = from, id = id, voice = clip)
            r.copy(chat = if (i >= 0) r.chat.toMutableList().also { it[i] = line.copy(at = r.chat[i].at) } else (r.chat + line).takeLast(MAX_CHAT))
        }
    }

    /**
     * Sends a piece of this phone's voice clip [id]: [frames] in order,
     * [cfg] with the first piece. Shows in this phone's chat as well.
     */
    fun sendVoice(id: String, seq: Int, cfg: ByteArray?, frames: List<ByteArray>, ms: Long, last: Boolean, live: Boolean, allFrames: List<ByteArray>, allCfg: ByteArray?) {
        if (roomKey == null) return
        send(Msg.Voice(id, seq, java.util.Base64.getEncoder().encodeToString(VoiceFrames.pack(frames)), last, live,
            cfg?.let { java.util.Base64.getEncoder().encodeToString(it) }, ms))
        // Only a voice note shows in the chat; talk is heard live and gone.
        if (!live && last) showClip("$me/$id", myName, me, allCfg, allFrames, ms, complete = true, live = false, mine = true)
    }
}
