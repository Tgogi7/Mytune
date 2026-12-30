package com.opentune.desktop

import com.opentune.data.model.Song
import com.opentune.data.together.Member
import com.opentune.data.together.NostrEvent
import com.opentune.data.together.RoomCode
import com.opentune.data.together.RoomPlayer
import com.opentune.data.together.RoomSession
import com.opentune.data.together.RoomTransport
import com.opentune.data.together.Schnorr
import com.opentune.data.together.Together
import java.util.concurrent.Executors
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * A phone and this computer in one Listen together room. The desktop hosts with its own player
 * (DesktopRoomPlayer, over the real Player); the phone is the same room code (core's RoomSession,
 * compiled here as it is) over a pretend player, as core's RoomSessionTest drives it. They talk
 * through an in-memory relay, in real time: knocking and being let in, following the host's song
 * and queue, a guest's pick landing in the desktop's queue, chat both ways, and being put out.
 */
class TogetherTest {
    private val thread = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + thread)

    @After fun tearDown() {
        scope.cancel()
        thread.close()
    }

    private class Hub {
        val flow = MutableSharedFlow<NostrEvent>(extraBufferCapacity = 256)
        fun transport() = object : RoomTransport {
            override val events: SharedFlow<NostrEvent> = flow
            override val connected: StateFlow<Int> = MutableStateFlow(1)
            override fun start() = Unit
            override fun publish(event: NostrEvent) = flow.tryEmit(event)
            override fun close() = Unit
        }

        /**
         * A poisoned event, as a relay in a bad moment can hand over: sealed under the room
         * code but opening to something that isn't a message at all. The listener must say so
         * and carry on — the room's listening was dying on one of these before, whole chats
         * freezing while everything else kept working.
         */
        fun poison(code: RoomCode) {
            val event = NostrEvent.signed(
                Schnorr.newPrivateKey(),
                Together.KIND,
                listOf(listOf("t", code.tag)),
                code.seal("neither json nor a message"),
            )
            flow.tryEmit(event)
        }
    }

    /** The phone's player, as far as a room sees it. */
    private class PhonePlayer : RoomPlayer {
        private val _queue = MutableStateFlow<List<Song>>(emptyList())
        private val _index = MutableStateFlow(0)
        private val _song = MutableStateFlow<Song?>(null)
        private val _upNext = MutableStateFlow<List<Int>>(emptyList())
        private val _pwr = MutableStateFlow(false)
        override val connected = MutableStateFlow(true).asStateFlow()
        override val currentSong = _song.asStateFlow()
        override val queue = _queue.asStateFlow()
        override val upNext = _upNext.asStateFlow()
        override val currentIndex = _index.asStateFlow()
        override val playWhenReady = _pwr.asStateFlow()
        /** Whether the player is stuck loading; a test sets it (see [buffering]). */
        private val _buffering = MutableStateFlow(false)
        override val isBuffering = _buffering.asStateFlow()
        fun buffering(on: Boolean) { _buffering.value = on }
        override val seeks: SharedFlow<Unit> = MutableSharedFlow(extraBufferCapacity = 8)
        /** How many times the room seeked this player. */
        var seeksByRoom = 0
        private var pos = 0L
        // A player that keeps time like a real one: from [since], the position advances by itself.
        private var clockFrom = 0L
        private var clockAt = 0L
        fun keepTime(from: Long) { clockFrom = from; clockAt = System.currentTimeMillis() }
        /** The position jumps to [at], as a skipped reading or a clock slip would make it. */
        fun jump(at: Long) { clockFrom = at; clockAt = System.currentTimeMillis() }
        override fun currentPositionMs() = if (clockAt == 0L) pos else clockFrom + (System.currentTimeMillis() - clockAt)
        override fun setRate(rate: Float) = Unit
        private fun refresh() {
            _song.value = _queue.value.getOrNull(_index.value)
            _upNext.value = ((_index.value + 1) until _queue.value.size).toList()
        }
        override fun play() { _pwr.value = true }
        override fun pause() { _pwr.value = false }
        override fun seekTo(positionMs: Long) { pos = positionMs; seeksByRoom++; if (clockAt != 0L) keepTime(positionMs) }
        override fun seekToItem(index: Int, positionMs: Long) { _index.value = index; pos = positionMs; if (clockAt != 0L) keepTime(positionMs); refresh() }
        override fun playAll(songs: List<Song>, startIndex: Int, shuffle: Boolean, source: String?, startPositionMs: Long) {
            _queue.value = songs; _index.value = startIndex; pos = startPositionMs; if (clockAt != 0L) keepTime(startPositionMs); refresh()
        }
        override fun replaceUpcoming(songs: List<Song>) { _queue.value = _queue.value.take(_index.value + 1) + songs; refresh() }
        override fun addToQueue(song: Song) { _queue.value = _queue.value + song; refresh() }
        override fun playNext(song: Song) {
            val at = _index.value + 1
            _queue.value = _queue.value.take(at) + song + _queue.value.drop(at)
            refresh()
        }
        override fun removeQueueItem(index: Int) {
            if (index > _index.value) { _queue.value = _queue.value.filterIndexed { n, _ -> n != index }; refresh() }
        }
        override fun moveQueueItem(from: Int, to: Int) {
            val q = _queue.value.toMutableList()
            if (from in q.indices && to in q.indices && from != to) {
                q.add(to, q.removeAt(from))
                _queue.value = q
                refresh()
            }
        }
        override fun playNow(song: Song) = addToQueue(song)
        override fun skipNext() = Unit
        override fun skipPrevious() = Unit
    }

    private suspend fun <T> onThread(f: () -> T): T = withContext(thread) { f() }

    private suspend fun waitFor(what: String, timeoutMs: Long = 10_000, check: () -> Boolean) {
        val until = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < until) {
            if (onThread(check)) return
            delay(50)
        }
        throw AssertionError("timed out waiting for: $what")
    }

    private fun song(n: Int) = Song("t${n.toString().padStart(10, '0')}", "Song $n", "Artist", null, "3:30")

    /**
     * One broken thing on the wire must never end the room's listening: a message that isn't
     * one, and a piece of talk whose hearing throws, each said and skipped — before, either
     * one of them froze a whole chat in place, everything else carrying on around it.
     */
    @Test fun aBrokenMessageNeverEndsTheListening() = runBlocking {
        val hub = Hub()
        val code = RoomCode.generate()
        val phone = PhonePlayer()
        val hostState = MutableStateFlow<Together.Room?>(Together.Room(code, true, "Asha"))
        val guestState = MutableStateFlow<Together.Room?>(Together.Room(code, false, "Ravi"))
        lateinit var host: RoomSession
        lateinit var guest: RoomSession
        onThread {
            host = RoomSession(code, "Asha", true, DesktopRoomPlayer, hub.transport(), hostState, {}, scope, askToJoin = false).also { it.start() }
            // The talk sink that throws, standing in for whatever a real one can meet:
            // hearing it must be said and skipped, not the end of listening.
            val brokenSink = com.opentune.data.together.TalkSink { _, _, _, _, _ -> error("the sink is broken") }
            guest = RoomSession(code, "Ravi", false, phone, hub.transport(), guestState, {}, scope, askToJoin = false, talkSink = brokenSink).also { it.start() }
        }
        waitFor("the guest is in") { guestState.value!!.phase == Together.Phase.Live }

        // A poisoned event on the wire: sealed with the room's code, but opening to
        // nothing that makes a message.
        hub.poison(code)
        delay(200)

        // A live voice piece whose hearing throws on the guest.
        onThread {
            host.sendVoice("clip1", 0, byteArrayOf(0x14, 0x08), listOf(ByteArray(64)), 1_000, last = true, live = true, allFrames = emptyList(), allCfg = byteArrayOf(0x14, 0x08))
        }
        delay(400)

        // The chat after both still arrives, both ways.
        onThread { host.say("still listening?") }
        waitFor("the guest reads it") { guestState.value!!.chat.any { !it.mine && it.text == "still listening?" } }
        onThread { guest.say("yes, still here") }
        waitFor("the host reads it") { hostState.value!!.chat.any { !it.mine && it.text == "yes, still here" } }
        onThread { host.stop(saying = true) }
        onThread { guest.stop(saying = false) }
    }

    @Test fun aPhoneJoinsARoomThisComputerHosts() = runBlocking {
        val hub = Hub()
        val code = RoomCode.generate()
        Player.cue((0 until 4).map(::song), 1)
        delay(300)
        val phone = PhonePlayer()
        val hostState = MutableStateFlow<Together.Room?>(Together.Room(code, true, "Asha"))
        val guestState = MutableStateFlow<Together.Room?>(Together.Room(code, false, "Ravi"))
        lateinit var host: RoomSession
        lateinit var guest: RoomSession
        onThread {
            host = RoomSession(code, "Asha", true, DesktopRoomPlayer, hub.transport(), hostState, {}, scope, askToJoin = true).also { it.start() }
            guest = RoomSession(code, "Ravi", false, phone, hub.transport(), guestState, {}, scope).also { it.start() }
        }

        // The phone knocks; the desktop lets it in.
        waitFor("the desktop sees Ravi knock") { hostState.value!!.requests.any { it.name == "Ravi" } }
        waitFor("the phone told to wait") { guestState.value!!.phase == Together.Phase.Waiting }
        val ravi: Member = hostState.value!!.requests.first()
        onThread { host.approve(ravi.id) }
        waitFor("the phone is in") { guestState.value!!.phase == Together.Phase.Live }
        assertEquals("Asha", guestState.value!!.hostName)

        // The phone plays the desktop's song, with the desktop's queue after it.
        waitFor("the phone on the desktop's song") { phone.currentSong.value?.title == "Song 1" }
        waitFor("the phone has the desktop's queue") { phone.queue.value.drop(phone.currentIndex.value + 1).map { it.title } == listOf("Song 2", "Song 3") }
        waitFor("both see two people") { hostState.value!!.members.size == 2 && guestState.value!!.members.size == 2 }

        // A song picked on the phone lands in the desktop's queue.
        onThread { assertTrue(guest.suggest(song(9))) }
        waitFor("the pick in the desktop's queue") { Player.queue.value.any { it.title == "Song 9" } }

        // Chat goes both ways.
        onThread { guest.say("hi from the phone") }
        waitFor("the desktop reads it") { hostState.value!!.chat.any { it.name == "Ravi" && it.text == "hi from the phone" } }
        onThread { host.say("hello from the desktop") }
        waitFor("the phone reads it") { guestState.value!!.chat.any { it.name == "Asha" && it.text == "hello from the desktop" } }

        // The host's switch reaches the phone.
        onThread { host.setOpen(true) }
        waitFor("the phone may control") { guestState.value!!.open }

        // Put out, the phone's room ends.
        onThread { host.remove(ravi.id) }
        waitFor("the phone is out") { guestState.value!!.phase == Together.Phase.Ended }
        waitFor("the desktop is alone again") { hostState.value!!.members.size == 1 }
        onThread { host.stop(saying = true) }
    }

    /** The DJ without AI: a command from a guest reaches the host, the songs go in under DJ Nep's name, and the answer comes back. */
    @Test fun djNepTakesCommandsFromTheChat() = runBlocking {
        val hub = Hub()
        val code = RoomCode.generate()
        val hostPlayer = PhonePlayer()
        val phone = PhonePlayer()
        onThread { hostPlayer.playAll(listOf(song(1)), 0, false, null, 0) }
        val hostState = MutableStateFlow<Together.Room?>(Together.Room(code, true, "Asha"))
        val guestState = MutableStateFlow<Together.Room?>(Together.Room(code, false, "Ravi"))
        lateinit var host: RoomSession
        lateinit var guest: RoomSession
        // A catalogue that answers every search with the same five songs and has no radio.
        val catalog = (11..15).map(::song)
        onThread {
            host = RoomSession(
                code, "Asha", true, hostPlayer, hub.transport(), hostState, {}, scope, askToJoin = false,
                djBrainFactory = { room ->
                    com.opentune.data.together.DjNep(
                        known = { emptySet() }, recent = { listOf(song(1)) },
                        add = room::djAdd, say = room::djLine,
                        ask = { to, text, options -> room.djPrivate(to, text, kind = "confirm", options = options) },
                        lookup = { _, limit -> catalog.take(limit) }, after = { _, _ -> emptyList() },
                    )
                },
            ).also { it.start() }
            guest = RoomSession(code, "Ravi", false, phone, hub.transport(), guestState, {}, scope, askToJoin = false).also { it.start() }
        }
        waitFor("the phone is in") { guestState.value!!.phase == Together.Phase.Live }
        onThread { host.setDj(com.opentune.data.together.DjSettings(on = true)) }
        waitFor("the phone knows the DJ is on") { guestState.value!!.dj?.on == true }

        // A word that isn't a command is a chat line, sent to everyone as written.
        onThread { guest.say("/hola") }
        waitFor("the host reads /hola as plain text") { hostState.value!!.chat.any { it.name == "Ravi" && it.text == "/hola" } }

        // A queue: three songs, under DJ Nep's name, and the DJ says so to the room.
        val before = hostPlayer.queue.value.size
        onThread { guest.say("/cola 3 reggaeton para bailar") }
        waitFor("three songs in the host's queue") { hostPlayer.queue.value.size == before + 3 }
        // A queue that names the artists: the best match first, and the rest from the
        // same artists and what plays along, not more of the same title.
        val beforeArtists = hostPlayer.queue.value.size
        onThread { guest.say("/cola 2 algo @@artist") }
        waitFor("two songs in for the artists") { hostPlayer.queue.value.size == beforeArtists + 2 }
        waitFor("they are DJ Nep's") { hostState.value!!.queue.takeLast(3).all { it.by == "DJ Nep" } }
        waitFor("the phone sees the queue as DJ Nep's") { guestState.value!!.queue.takeLast(3).all { it.by == "DJ Nep" } }
        waitFor("the phone sees its own ask") { guestState.value!!.chat.any { it.mine && it.text.contains("3") && it.text.contains("reggaeton") } }
        waitFor("the host sees the DJ's line") { hostState.value!!.chat.any { it.dj && it.name == "DJ Nep" } }
        waitFor("the phone sees the DJ's line") { guestState.value!!.chat.any { it.dj && it.name == "DJ Nep" } }
        assertTrue("the ask went to the host only, never to the room as chat", hostState.value!!.chat.none { it.name == "Ravi" && it.text.contains("reggaeton") })

        // One song with a name no title matches: offered back as numbered options, picked by number.
        val beforeOne = hostPlayer.queue.value.size
        onThread { guest.say("/cancion zzz") }
        waitFor("the phone is offered choices") { guestState.value!!.chat.any { it.dj && it.text.contains("/cancion") } }
        // The choices themselves are in the line: an ask to pick a number without the
        // numbers to pick from was no ask at all.
        waitFor("the choices are written under the ask") { guestState.value!!.chat.any { it.dj && it.text.contains("/cancion") && it.text.contains("2. ") } }
        // The host, asking itself, sees its own private answer too (its messages never come back).
        onThread { host.say("/cancion zzz") }
        waitFor("the host is offered its own choices") { hostState.value!!.chat.any { it.dj && it.text.contains("2. ") } }
        onThread { guest.say("/cancion 2") }
        waitFor("one song in") { hostPlayer.queue.value.size == beforeOne + 1 }
        waitFor("the phone is told which") { guestState.value!!.chat.any { it.dj && it.text.contains("Song 12") } }

        // The HOST's own command: its message never comes back from the relays, so it used to
        // be asked and never answered. Now it goes to the DJ directly.
        val beforeMine = hostPlayer.queue.value.size
        val djLinesBefore = hostState.value!!.chat.count { it.dj }
        onThread { host.say("/cola 2 algo") }
        waitFor("two songs in the host's queue, from the host's own ask") { hostPlayer.queue.value.size == beforeMine + 2 }
        waitFor("the host reads the DJ's answer to itself") { hostState.value!!.chat.count { it.dj } == djLinesBefore + 1 }
        waitFor("the host's ask is on its own screen") { hostState.value!!.chat.any { it.mine && it.text.contains("2") } }
        assertTrue("the host's ask never went out as chat", guestState.value!!.chat.none { it.name == "Asha" && it.text.contains("algo") })

        // Help stays on the phone; nothing reaches the host.
        val hostLines = hostState.value!!.chat.size
        onThread { guest.say("/ayuda") }
        waitFor("the phone is told what it can ask") { guestState.value!!.chat.any { it.system && it.text.contains("/cola") } }
        delay(300)
        assertEquals("help is local", hostLines, hostState.value!!.chat.size)
        onThread { host.stop(saying = true) }
    }

    /** The jam's own server: the tunnel's relay is built from ITS address and token, as text, and never throws. */
    @Test fun theTunnelsRelayComesFromTheJamsOwnServer() {
        val t = com.opentune.data.together.Together
        // The jam's settings live in the app's own preferences: a fresh set, as a new install's.
        runCatching { t.init(android.content.Context(kotlin.io.path.createTempDirectory("jam").toFile())) }
        t.setJamServer("", "")
        assertEquals("no address: the public relays stand in", t.RELAYS, t.relayUrls(tunnel = true))
        t.setJamServer("https://abc.trycloudflare.com/", "mi token")
        assertEquals(listOf("wss://abc.trycloudflare.com/relay?token=mi+token"), t.relayUrls(tunnel = true))
        t.setJamServer("http://192.168.1.10:8080", "")
        assertEquals(listOf("ws://192.168.1.10:8080/relay"), t.relayUrls(tunnel = true))
        // Given as the relay's own address, it's understood.
        t.setJamServer("wss://abc.trycloudflare.com", "x")
        assertEquals(listOf("wss://abc.trycloudflare.com/relay?token=x"), t.relayUrls(tunnel = true))
        t.setJamServer("esto no es una direccion", "x")
        assertEquals(t.RELAYS, t.relayUrls(tunnel = true))
        assertEquals(t.RELAYS, t.relayUrls(tunnel = false))
        t.setJamServer("", "")
    }

    /** A host whose player rebuffers for a moment doesn't pause the room: only a stall that lasts does. */
    @Test fun aMomentsRebufferOnTheHostDoesntPauseTheRoom() = runBlocking {
        val hub = Hub()
        val code = RoomCode.generate()
        val hostPlayer = PhonePlayer()
        val phone = PhonePlayer()
        val hostState = MutableStateFlow<Together.Room?>(Together.Room(code, true, "Asha"))
        val guestState = MutableStateFlow<Together.Room?>(Together.Room(code, false, "Ravi"))
        lateinit var host: RoomSession
        lateinit var guest: RoomSession
        onThread {
            hostPlayer.playAll(listOf(song(1)), 0, false, null, 0)
            hostPlayer.play()
            host = RoomSession(code, "Asha", true, hostPlayer, hub.transport(), hostState, {}, scope, askToJoin = false).also { it.start() }
            guest = RoomSession(code, "Ravi", false, phone, hub.transport(), guestState, {}, scope, askToJoin = false).also { it.start() }
        }
        waitFor("the phone is in and playing") { guestState.value!!.phase == Together.Phase.Live && phone.playWhenReady.value }
        onThread { hostPlayer.buffering(true) }
        delay(1_200)
        assertTrue("a rebuffer under two seconds isn't told to the room", guestState.value!!.playing)
        waitFor("a stall that lasts is told", timeoutMs = 8_000) { !guestState.value!!.playing }
        assertTrue("the host itself still means to play", hostPlayer.playWhenReady.value)
        onThread { hostPlayer.buffering(false) }
        waitFor("and going on is told") { guestState.value!!.playing }
        onThread { host.stop(saying = true); guest.stop(saying = true) }
    }

    /**
     * A guest seeks for a gap on two checks running and no sooner than three seconds after the
     * last seek: one reading off never cuts the song, and a jumpy reading can't cut it again and again.
     */
    @Test fun aGuestSeeksOnlyForAGapThatLasts() = runBlocking {
        val hub = Hub()
        val code = RoomCode.generate()
        val hostPlayer = PhonePlayer()
        val phone = PhonePlayer()
        val hostState = MutableStateFlow<Together.Room?>(Together.Room(code, true, "Asha"))
        val guestState = MutableStateFlow<Together.Room?>(Together.Room(code, false, "Ravi"))
        lateinit var host: RoomSession
        lateinit var guest: RoomSession
        onThread {
            hostPlayer.playAll(listOf(song(1)), 0, false, null, 0)
            hostPlayer.keepTime(30_000)
            // Both keep time like real players: the gap is only what the test makes.
            phone.keepTime(0)
            hostPlayer.play()
            host = RoomSession(code, "Asha", true, hostPlayer, hub.transport(), hostState, {}, scope, askToJoin = false).also { it.start() }
            guest = RoomSession(code, "Ravi", false, phone, hub.transport(), guestState, {}, scope, askToJoin = false).also { it.start() }
        }
        waitFor("the phone is in and playing") { guestState.value!!.phase == Together.Phase.Live && phone.playWhenReady.value }
        val seeks0 = phone.seeksByRoom
        // A reading off for a blink: back before two checks have seen it.
        onThread { phone.jump(phone.currentPositionMs() + 5_000) }
        delay(60)
        onThread { phone.jump(phone.currentPositionMs() - 5_000) }
        delay(900)
        assertEquals("one reading off doesn't seek", seeks0, phone.seeksByRoom)
        // A gap that stays: seeked once, on the second check.
        onThread { phone.jump(phone.currentPositionMs() + 5_000) }
        waitFor("a gap that lasts is closed") { phone.seeksByRoom > seeks0 }
        val afterFirst = phone.seeksByRoom
        // The gap comes back at once: the player is left alone for three seconds.
        delay(700)
        onThread { phone.jump(phone.currentPositionMs() + 5_000) }
        delay(1_500)
        assertEquals("no second seek within three seconds of the last", afterFirst, phone.seeksByRoom)
        waitFor("then it's closed", timeoutMs = 6_000) { phone.seeksByRoom > afterFirst }
        onThread { host.stop(saying = true); guest.stop(saying = true) }
    }

    /** The asks' own grammar: @@ for artists, @ for genre, # for the rest, and the special modes. */
    @Test fun anAskCanSayWhatItMeans() {
        val plain = com.opentune.data.together.parseAsk("se preparó @@ozuna, becky g @reggaeton #para bailar")
        assertEquals("se preparó", plain.what)
        assertEquals(listOf("ozuna", "becky g"), plain.artists)
        assertEquals("reggaeton", plain.genre)
        assertEquals("para bailar", plain.extra)
        assertEquals("auto", plain.mode)
        assertEquals("random", com.opentune.data.together.parseAsk("azar").mode)
        assertEquals("random", com.opentune.data.together.parseAsk("sorpréndeme").mode)
        assertEquals("like", com.opentune.data.together.parseAsk("como esta").mode)
        assertEquals("like", com.opentune.data.together.parseAsk("like this").mode)
        assertEquals("", com.opentune.data.together.parseAsk("@@ozuna").what)
        assertEquals(listOf("ozuna"), com.opentune.data.together.parseAsk("@@ozuna").artists)
    }

    @Test fun commandsAreReadOnlyAtTheStart() {
        val on = com.opentune.data.together.DjSettings(on = true)
        assertTrue(com.opentune.data.together.DjCommands.parse("hola /cola", on, false) is com.opentune.data.together.DjCommands.Parsed.Plain)
        assertTrue(com.opentune.data.together.DjCommands.parse("/hola", on, false) is com.opentune.data.together.DjCommands.Parsed.Plain)
        val q = com.opentune.data.together.DjCommands.parse("/cola 10 reggaeton", on, false) as com.opentune.data.together.DjCommands.Parsed.Request
        assertEquals("queue", q.action); assertEquals(10, q.count); assertEquals("reggaeton", q.text)
        val s = com.opentune.data.together.DjCommands.parse("@cancion despacito", on, false) as com.opentune.data.together.DjCommands.Parsed.Request
        assertEquals("song", s.action); assertEquals("despacito", s.text)
        assertTrue(com.opentune.data.together.DjCommands.parse("/ayuda", on, false) is com.opentune.data.together.DjCommands.Parsed.Local)
        // With the DJ off, a command answers here and goes nowhere.
        assertTrue(com.opentune.data.together.DjCommands.parse("/cola 5 x", com.opentune.data.together.DjSettings(on = false), false) is com.opentune.data.together.DjCommands.Parsed.Local)
    }
}
