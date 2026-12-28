package com.opentune.data.together

import com.opentune.data.DebugLog as Log
import com.opentune.data.Http
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener

/** One Nostr event (NIP-01), as relays pass them around. */
data class NostrEvent(
    val id: String,
    val pubkey: String,
    val createdAt: Long,
    val kind: Int,
    val tags: List<List<String>>,
    val content: String,
    val sig: String,
) {
    fun toJson(): JsonObject = buildJsonObject {
        put("id", id); put("pubkey", pubkey); put("created_at", createdAt); put("kind", kind)
        put("tags", buildJsonArray { tags.forEach { t -> add(buildJsonArray { t.forEach { add(JsonPrimitive(it)) } }) } })
        put("content", content); put("sig", sig)
    }

    companion object {
        /** Builds and signs an event; [privateKey] is the sender's session key. */
        fun signed(privateKey: ByteArray, kind: Int, tags: List<List<String>>, content: String, createdAt: Long = System.currentTimeMillis() / 1000): NostrEvent {
            val pubkey = Schnorr.publicKey(privateKey).toHex()
            val id = MessageDigest.getInstance("SHA-256").digest(serialize(pubkey, createdAt, kind, tags, content).toByteArray())
            return NostrEvent(id.toHex(), pubkey, createdAt, kind, tags, content, Schnorr.sign(id, privateKey).toHex())
        }

        /** The exact text an event id is the hash of: `[0,pubkey,created_at,kind,tags,content]`, NIP-01 escaping. */
        internal fun serialize(pubkey: String, createdAt: Long, kind: Int, tags: List<List<String>>, content: String): String = buildString {
            append("[0,\"").append(pubkey).append("\",").append(createdAt).append(',').append(kind).append(",[")
            tags.forEachIndexed { i, t ->
                if (i > 0) append(',')
                append('[')
                t.forEachIndexed { j, v -> if (j > 0) append(','); quote(v) }
                append(']')
            }
            append("],")
            quote(content)
            append(']')
        }

        private fun StringBuilder.quote(s: String) {
            append('"')
            for (c in s) when (c) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
            }
            append('"')
        }

        /** An event out of a relay's `["EVENT", sub, {...}]`, or null. */
        fun parse(o: JsonObject): NostrEvent? = runCatching {
            NostrEvent(
                id = (o["id"] as JsonPrimitive).content,
                pubkey = (o["pubkey"] as JsonPrimitive).content,
                createdAt = (o["created_at"] as JsonPrimitive).longOrNull ?: return null,
                kind = (o["kind"] as JsonPrimitive).intOrNull ?: return null,
                tags = (o["tags"] as JsonArray).map { t -> (t as JsonArray).map { (it as JsonPrimitive).content } },
                content = (o["content"] as JsonPrimitive).content,
                sig = (o["sig"] as JsonPrimitive).content,
            )
        }.getOrNull()
    }
}

/**
 * Connections to several Nostr relays at once, all carrying one
 * subscription. Each incoming event is handed on once, so a room keeps
 * working as long as any one relay does. Dropped connections come back
 * with growing pauses.
 *
 * Publishing is narrower than listening, on purpose. A room's state goes
 * out every few seconds, and a public relay that sees the same phone
 * writing to ten of them at once starts refusing ("you are noting too
 * much", then a ban — see CAMBIOS.md). So an event goes to at most
 * [publishTo] relays: the healthiest connected ones, in order, starting
 * with the house's own relay when one is set (see [ownRelay]). A relay
 * that refused an event is left alone for a while, and the next one in
 * line takes its turn. Every relay still listens, so a guest hears the
 * host through whichever relays the two share.
 */
class RelayPool(
    private val urls: List<String>,
    /** Every filter goes in the one subscription: an event matching any of them comes. */
    private val filters: List<JsonObject>,
    /** How many relays an event is sent to; see the class note. */
    private val publishTo: Int = PUBLISH_TO,
) : RoomTransport {
    constructor(urls: List<String>, filter: JsonObject) : this(urls, listOf(filter))

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val client: OkHttpClient = Http.client.newBuilder()
        .pingInterval(25, TimeUnit.SECONDS)
        .readTimeout(0, TimeUnit.MILLISECONDS)
        .build()
    private val json = Json { ignoreUnknownKeys = true }
    private val sockets = mutableMapOf<String, WebSocket>()
    private val open = mutableSetOf<String>()
    private val seen = object : LinkedHashMap<String, Unit>(256, .75f, false) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Unit>?) = size > 2000
    }
    private val jobs = mutableListOf<Job>()
    @Volatile private var closed = false
    /** Per relay: when it last took an event, and until when it's left alone after refusing one. */
    private val health = HashMap<String, RelayHealth>()
    /** Refusals since the last time they were said in the log, by relay: one line a minute, not one per event. */
    private val refusals = HashMap<String, Pair<Long, Int>>()

    private class RelayHealth { @Volatile var okAt = 0L; @Volatile var badUntil = 0L }
    /** Cuts short every relay's wait before its next try (see [wake]). */
    private val wakeups = MutableSharedFlow<Unit>(extraBufferCapacity = 1)

    private val _events = MutableSharedFlow<NostrEvent>(extraBufferCapacity = 1024)
    override val events: SharedFlow<NostrEvent> = _events.asSharedFlow()

    /** How many relays are connected right now. */
    private val _connected = MutableStateFlow(0)
    override val connected: StateFlow<Int> = _connected.asStateFlow()

    override fun start() {
        urls.forEach { url -> jobs += scope.launch { keepConnected(url) } }
    }

    /**
     * The house's own relay (see SERVIDOR-DEBIAN.md): when set, it's first in
     * [urls] and so first to publish through and last to be left out.
     */
    @Volatile var ownRelay: String? = null

    private suspend fun keepConnected(url: String) {
        var backoff = 2_000L
        while (!closed) {
            val done = kotlinx.coroutines.CompletableDeferred<Unit>()
            val ws = client.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
                override fun onOpen(webSocket: WebSocket, response: Response) {
                    synchronized(open) { open += url; _connected.value = open.size }
                    JamLog.event("relay", "$url is carrying the room (${open.size} now)")
                    backoff = 2_000L
                    webSocket.send(buildJsonArray { add(JsonPrimitive("REQ")); add(JsonPrimitive(SUB)); filters.forEach { add(it) } }.toString())
                }

                override fun onMessage(webSocket: WebSocket, text: String) = handle(url, text)

                override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { done.complete(Unit) }

                override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                    Log.w(TAG, "$url: ${t.message}")
                    JamLog.event("relay", "$url dropped: ${t.message?.take(80) ?: t.javaClass.simpleName}")
                    done.complete(Unit)
                }
            })
            synchronized(sockets) { sockets[url] = ws }
            done.await()
            synchronized(open) { open -= url; _connected.value = open.size }
            if (closed) break
            val woken = kotlinx.coroutines.withTimeoutOrNull(backoff) { wakeups.first() } != null
            backoff = if (woken) 2_000L else (backoff * 2).coerceAtMost(60_000L)
        }
    }

    private fun handle(url: String, text: String) {
        val msg = runCatching { json.parseToJsonElement(text) as? JsonArray }.getOrNull() ?: return
        when ((msg.getOrNull(0) as? JsonPrimitive)?.contentOrNull) {
            "EVENT" -> {
                val event = (msg.getOrNull(2) as? JsonObject)?.let(NostrEvent::parse) ?: return
                val fresh = synchronized(seen) { seen.put(event.id, Unit) == null }
                if (fresh && !_events.tryEmit(event)) {
                    // A room this far behind is said to be: a message lost is a
                    // symptom worth reading back.
                    JamLog.event("relay", "the room fell behind and an event was dropped")
                }
            }
            "OK" -> {
                val h = synchronized(health) { health.getOrPut(url) { RelayHealth() } }
                if ((msg.getOrNull(2) as? JsonPrimitive)?.content == "false") {
                    val why = msg.getOrNull(3).toString().trim('"')
                    // A relay that refuses is left out of publishing for a while; a ban, longer.
                    val banned = "banned" in why || "blocked" in why
                    h.badUntil = System.currentTimeMillis() + if (banned) BANNED_REST_MS else REFUSED_REST_MS
                    // Said once a minute per relay, with the count: a refusal per event was
                    // a line per event, and the log itself became the busiest writer in the room.
                    val (lastAt, n) = synchronized(refusals) { refusals[url] ?: (0L to 0) }
                    if (System.currentTimeMillis() - lastAt > 60_000) {
                        JamLog.event("relay", "$url refused an event: $why${if (n > 0) " ($n more since the last time said)" else ""}; publishing rests on the others for a while")
                        synchronized(refusals) { refusals[url] = System.currentTimeMillis() to 0 }
                    } else synchronized(refusals) { refusals[url] = lastAt to (n + 1) }
                } else {
                    h.okAt = System.currentTimeMillis()
                    h.badUntil = 0
                }
            }
            "NOTICE", "CLOSED" -> {
                Log.w(TAG, "$url: $text")
                JamLog.event("relay", "$url said: ${text.take(200)}")
            }
        }
    }

    /** Sends [event] to every connected relay; false if none is connected. */
    override fun publish(event: NostrEvent): Boolean {
        synchronized(seen) { seen[event.id] = Unit } // our own copy coming back isn't news
        val frame = buildJsonArray { add(JsonPrimitive("EVENT")); add(event.toJson()) }.toString()
        val now = System.currentTimeMillis()
        val openNow = synchronized(open) { open.toList() }
        val healthy = openNow.filter { url -> (synchronized(health) { health[url]?.badUntil } ?: 0L) <= now }
        // Nothing healthy is no reason to stay quiet: better to try the ones that
        // refused than to drop the message. Otherwise the healthiest few go first.
        val pool = if (healthy.isEmpty()) openNow else healthy
        val targets = pool
            .sortedWith(
                compareBy<String> { if (it == ownRelay) 0 else 1 } // the house's relay first
                    .thenByDescending { url -> synchronized(health) { health[url]?.okAt } ?: 0L }, // then those that took an event most recently
            )
            .take(publishTo.coerceAtLeast(1))
            .mapNotNull { synchronized(sockets) { sockets[it] } }
        targets.forEach { it.send(frame) }
        return targets.isNotEmpty()
    }

    /** The device is back in use (its screen on): relays dropped meanwhile are tried again now. */
    override fun wake() {
        wakeups.tryEmit(Unit)
    }

    override fun close() {
        closed = true
        synchronized(sockets) { sockets.values.forEach { it.close(1000, null) }; sockets.clear() }
        scope.cancel()
        _connected.value = 0
    }

    companion object {
        private const val TAG = "RelayPool"
        private const val SUB = "room"
        /** How many relays each event is sent to (see the class note). */
        const val PUBLISH_TO = 3
        /** How long a relay that refused an event is left out of publishing. */
        private const val REFUSED_REST_MS = 2 * 60_000L
        /** How long a relay that banned this device is left out. */
        private const val BANNED_REST_MS = 15 * 60_000L
    }
}
