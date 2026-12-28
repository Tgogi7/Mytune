package com.opentune.desktop

import com.opentune.data.together.Together
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ShortBuffer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.atomic.AtomicBoolean
import javax.sound.sampled.AudioFormat
import javax.sound.sampled.AudioSystem
import javax.sound.sampled.SourceDataLine
import javax.sound.sampled.TargetDataLine
import kotlin.concurrent.thread
import org.bytedeco.ffmpeg.global.avcodec
import org.bytedeco.javacv.FFmpegFrameGrabber
import org.bytedeco.javacv.FFmpegFrameRecorder
import org.bytedeco.javacv.Frame

/**
 * The room's voice on the desktop: the microphone by way of Java Sound, the AAC by way of
 * the FFmpeg the desktop already plays through. What it hands on and what it takes in are
 * the phone's own shapes — a piece of AAC frames with the codec's setup first, and clips to
 * play or talk streaming in — so a room never knows whether a voice was a phone's or a
 * computer's.
 */
private const val RATE = 16_000
private const val BITRATE = 24_000
/** Samples in one AAC-LC frame. */
private const val FRAME_SAMPLES = 1024

/** ms of audio in [frames] AAC frames. */
private fun framesMs(frames: Int): Long = frames * FRAME_SAMPLES * 1000L / RATE

/**
 * Says, frame by frame, whether someone is speaking: louder than the room's
 * own noise for two frames in a row opens it, and it stays open for
 * [hangFrames] after the voice stops, so the gaps between words don't cut
 * a sentence up. The noise floor follows the quiet parts, so a fan or
 * traffic doesn't hold it open. (The phone's own gate, word for word.)
 */
private class SpeechGate(private val hangFrames: Int = 10) {
    private var floor = 200.0
    private var loudRun = 0
    private var hang = 0
    var open = false
        private set

    fun next(rms: Double): Boolean {
        val loud = rms > maxOf(floor * 3.0, 350.0)
        // Down quickly, up slowly, and slower still while someone talks.
        floor = when {
            rms < floor -> floor * 0.8 + rms * 0.2
            open -> floor * 0.998 + rms * 0.002
            else -> floor * 0.98 + rms * 0.02
        }.coerceIn(30.0, 6_000.0)
        if (loud) {
            loudRun++
            if (loudRun >= 2) { open = true; hang = hangFrames }
        } else {
            loudRun = 0
            if (open && --hang <= 0) open = false
        }
        return open
    }

    companion object {
        fun rms(pcm: ByteArray, bytes: Int): Double {
            var sum = 0.0
            val n = bytes / 2
            if (n == 0) return 0.0
            for (i in 0 until n) {
                val v = ((pcm[2 * i + 1].toInt() shl 8) or (pcm[2 * i].toInt() and 0xFF)).toShort().toDouble()
                sum += v * v
            }
            return kotlin.math.sqrt(sum / n)
        }
    }
}

/**
 * The AAC codec's own setup (AudioSpecificConfig) for the frames this room's voices use:
 * AAC-LC, 16 kHz, one channel.
 */
private val ASC = byteArrayOf(0x14, 0x08)

/**
 * The AAC codec's own setup (AudioSpecificConfig) as the ADTS header's fields: the profile,
 * the rate's index and the channels, read out of [cfg] (the phone's encoder says it, and it
 * isn't always the LC/16k/mono this room's own voices use); null keeps the defaults.
 */
private class AdtsProfile(val aot: Int, val freqIndex: Int, val channels: Int)

private fun profileOf(cfg: ByteArray?): AdtsProfile? {
    if (cfg == null || cfg.size < 2) return null
    val aot = ((cfg[0].toInt() and 0xFF) shr 3) and 0x1F
    val freqIndex = (((cfg[0].toInt() and 0xFF) and 0x07) shl 1) or ((cfg[1].toInt() and 0xFF) shr 7 and 0x01)
    val channels = (cfg[1].toInt() and 0xFF) shr 3 and 0x07
    return if (freqIndex in 0..12 && channels in 1..2 && aot in 1..5) AdtsProfile(aot, freqIndex, channels) else null
}

/** An ADTS frame around [au]: the raw access unit with a header the grabber can read, saying
 * what [p] (or the room's own defaults) says the audio is. */
private fun adts(au: ByteArray, p: AdtsProfile? = null): ByteArray {
    val aot = p?.aot ?: 2
    val freqIndex = p?.freqIndex ?: 8
    val channels = p?.channels ?: 1
    val len = au.size + 7
    val out = ByteArray(au.size + 7)
    out[0] = 0xFF.toByte()
    out[1] = 0xF1.toByte() // no CRC
    out[2] = (((aot - 1 and 0x03) shl 6) or ((freqIndex and 0x0F) shl 2) or ((channels shr 2) and 0x01)).toByte()
    out[3] = (((channels and 0x03) shl 6) or ((len shr 11) and 0x03)).toByte()
    out[4] = ((len shr 3) and 0xFF).toByte()
    out[5] = (((len and 0x07) shl 5) or 0x1F).toByte()
    out[6] = 0xC0.toByte()
    System.arraycopy(au, 0, out, 7, au.size)
    return out
}

/** One voice piece as a file the grabber can read, so a stream never has to wait on itself. */
private fun tempAdts(cfg: ByteArray?, frames: List<ByteArray>): File {
    val p = profileOf(cfg)
    val f = File.createTempFile("voice", ".aac", java.io.File(System.getProperty("java.io.tmpdir")))
    f.deleteOnExit()
    f.outputStream().use { out -> frames.forEach { out.write(adts(it, p)) } }
    return f
}

/**
 * Records the microphone as AAC, handing it on about once a second while it records
 * ([onPiece]), and stopping by itself at [maxMs] — the phone's own recorder's shape, run
 * on Java Sound and FFmpeg instead of AudioRecord and MediaCodec.
 *
 * With [gate], it's an open mic for a call: only speech is sent. Each stretch of speech is
 * its own clip, its last piece marked last, and [onSpeaking] says when one starts and ends.
 * [muted] sends nothing.
 */
class DesktopVoiceRecorder(
    private val maxMs: Long,
    private val gate: Boolean = false,
    private val onSpeaking: (Boolean) -> Unit = {},
    private val onPiece: (cfg: ByteArray?, frames: List<ByteArray>, msSoFar: Long, last: Boolean) -> Unit,
) {
    @Volatile private var running = false
    @Volatile var muted = false
    private var worker: Thread? = null

    val isRecording get() = running

    fun start(): Boolean {
        if (running) return false
        val format = AudioFormat(RATE.toFloat(), 16, 1, true, false)
        val line = runCatching { AudioSystem.getTargetDataLine(format) }.getOrNull() ?: return false
        runCatching { line.open(format) }.getOrElse { return false }
        line.start()
        val recorded = AacStream()
        val recorder = runCatching {
            FFmpegFrameRecorder(recorded, 1).apply {
                setFormat("adts")
                setSampleRate(RATE)
                setAudioChannels(1)
                setAudioBitrate(BITRATE)
                setAudioCodec(avcodec.AV_CODEC_ID_AAC)
            }
        }.getOrNull() ?: run { line.stop(); line.close(); return false }
        runCatching { recorder.start() }.getOrElse {
            runCatching { recorder.release() }
            line.stop(); line.close()
            return false
        }
        running = true
        worker = thread(name = "voice-record") {
            try {
                record(line, recorder, recorded)
            } catch (e: Exception) {
                com.opentune.data.DebugLog.w("Voice", "Recording failed", e)
            } finally {
                runCatching { line.stop() }
                runCatching { line.close() }
                runCatching { recorder.stop() }
                runCatching { recorder.release() }
                running = false
            }
        }
        return true
    }

    /** Ends the recording; the last piece goes out from the recording thread. */
    fun stop() {
        running = false
    }

    /** Turns [pcm]'s first [bytes] up by the room's microphone gain ([Together.micGain]). */
    private fun gain(pcm: ByteArray, bytes: Int) {
        val g = Together.micGain.value
        if (g == 1f) return
        for (i in 0 until bytes / 2) {
            val v = ((pcm[2 * i + 1].toInt() shl 8) or (pcm[2 * i].toInt() and 0xFF)).toShort() * g
            val c = v.coerceIn(-32768f, 32767f).toInt()
            pcm[2 * i] = (c and 0xFF).toByte()
            pcm[2 * i + 1] = ((c shr 8) and 0xFF).toByte()
        }
    }

    private fun record(line: TargetDataLine, recorder: FFmpegFrameRecorder, recorded: AacStream) {
        val pcm = ByteArray(FRAME_SAMPLES * 2)
        var cfg: ByteArray? = null
        var cfgSent = false
        var pending = mutableListOf<ByteArray>()
        var total = 0
        var samplesIn = 0L
        var done = false
        // A call's pieces are twice as long: half the messages, half the signing and
        // relaying, for speech a listener a second behind can't hear the join in anyway.
        val framesPerPiece = if (gate) RATE * 2 / FRAME_SAMPLES else RATE / FRAME_SAMPLES
        val speech = SpeechGate()
        val voiced = ArrayDeque<Boolean>()
        // The frames just before speech starts, so its first sound isn't clipped.
        val preroll = ArrayDeque<ByteArray>()
        var spurt = false
        var spurtCfgSent = false
        var spurtFrames = 0
        val startAt = System.currentTimeMillis()
        while (!done) {
            val stopNow = !running || framesMs((samplesIn / FRAME_SAMPLES).toInt()) >= maxMs
            val n = line.read(pcm, 0, pcm.size)
            if (n > 0) {
                gain(pcm, n)
                val samples = ShortArray(n / 2)
                for (i in samples.indices) samples[i] = ((pcm[2 * i + 1].toInt() shl 8) or (pcm[2 * i].toInt() and 0xFF)).toShort()
                recorder.recordSamples(RATE, 1, ShortBuffer.wrap(samples))
                samplesIn += n / 2
                if (gate) voiced.addLast(speech.next(SpeechGate.rms(pcm, n)) && !muted)
            }
            // What the encoder has made of what went in: raw access units, ready to travel.
            for (au in recorded.drain()) {
                val bytes = au
                if (cfg == null) cfg = recorded.headerCfg() ?: ASC
                if (gate) {
                    val talk = voiced.removeFirstOrNull() ?: spurt
                    if (talk) {
                        if (!spurt) {
                            spurt = true
                            spurtCfgSent = false
                            pending = preroll.toMutableList()
                            preroll.clear()
                            spurtFrames = pending.size
                            onSpeaking(true)
                        }
                        pending += bytes
                        spurtFrames++
                    } else {
                        preroll.addLast(bytes)
                        while (preroll.size > 3) preroll.removeFirst()
                    }
                    val end = spurt && !talk
                    if (spurt && (pending.size >= framesPerPiece || end)) {
                        onPiece(if (spurtCfgSent) null else cfg, pending, framesMs(spurtFrames), end)
                        spurtCfgSent = true
                        pending = mutableListOf()
                    }
                    if (end) { spurt = false; onSpeaking(false) }
                } else {
                    if (cfg == null) cfg = recorded.headerCfg() ?: ASC
                    if (bytes.isNotEmpty()) { pending += bytes; total++ }
                }
            }
            if (!gate && (pending.size >= framesPerPiece || stopNow) && cfg != null) {
                onPiece(if (cfgSent) null else cfg, pending, framesMs(total), stopNow)
                cfgSent = true
                pending = mutableListOf()
            }
            if (stopNow) done = true
            // The wall clock too: a long call ends on time even if the frames drift.
            if (System.currentTimeMillis() - startAt > maxMs + 2_000) done = true
        }
        // A recording too short to make a single frame still ends, with nothing in it.
        if (!gate && !cfgSent && cfg != null) onPiece(cfg, pending, framesMs(total), true)
    }
}

/**
 * The ADTS stream an FFmpegFrameRecorder writes, read back as the raw AAC access units the
 * room's messages carry: complete frames come out as they're written, the tail of a
 * half-written one waits for the rest.
 */
private class AacStream : java.io.OutputStream() {
    private val buffer = ByteArrayOutputStream()
    private var header: ByteArray? = null

    @Synchronized
    override fun write(b: Int) {
        buffer.write(b)
    }

    @Synchronized
    override fun write(b: ByteArray, off: Int, len: Int) {
        buffer.write(b, off, len)
    }

    /** The complete AAC access units written so far; a partial frame stays for its rest. */
    @Synchronized
    fun drain(): List<ByteArray> {
        val all = buffer.toByteArray()
        buffer.reset()
        val out = mutableListOf<ByteArray>()
        var i = 0
        while (i + 7 <= all.size) {
            if (all[i] != 0xFF.toByte() || (all[i + 1].toInt() and 0xF0) != 0xF0) { i++; continue }
            val len = (((all[i + 3].toInt() and 0x03) shl 11) or ((all[i + 4].toInt() and 0xFF) shl 3) or ((all[i + 5].toInt() and 0xE0) shr 5))
            if (len < 8 || i + len > all.size) break
            if (header == null && all.size >= i + len) {
                val aot = ((all[i + 2].toInt() shr 6) and 0x03) + 1
                val freqIdx = (all[i + 2].toInt() shr 2) and 0x0F
                if (freqIdx != 15) {
                    val chan = ((all[i + 2].toInt() and 0x01) shl 2) or ((all[i + 3].toInt() shr 6) and 0x03)
                    val bits = (aot shl 27) or (freqIdx shl 23) or (chan shl 19)
                    header = byteArrayOf(((bits shr 24) and 0xFF).toByte(), ((bits shr 16) and 0xFF).toByte())
                }
            }
            out.add(all.copyOfRange(i + 7, i + len))
            i += len
        }
        if (i < all.size) buffer.write(all, i, all.size - i)
        return out
    }

    /**
     * The AAC setup (AudioSpecificConfig) the encoder itself said, read off the first frame's
     * ADTS header: its profile, its sampling rate index and its channels, packed as the room's
     * messages carry them. Null when no whole frame has come out yet, or when the rate isn't
     * one an index names (never the case for this room's own voices).
     */
    @Synchronized
    fun headerCfg(): ByteArray? = header
}

/**
 * Plays AAC voice clips: live talk as its pieces arrive ([talk]), each clip on its own line
 * so several people talking at once are heard together, and saved notes from the chat
 * ([play]), one after another. The music ducks under them on the phone; here it plays over
 * it, as loud as [Together.talkVolume] says.
 */
class DesktopVoicePlayer {
    /** The voice note playing from the chat, by clip id; null when none. */
    var onPlaying: ((String?) -> Unit)? = null

    private val talk = ConcurrentHashMap<String, Track>()
    private val noteLock = Any()
    private var note: Track? = null

    @Volatile private var volume = Together.talkVolume.value

    /** How loud the room's voices are, 0..2, from the first line to the last. */
    fun setVolume(v: Float) {
        volume = v.coerceIn(0f, 2f)
    }

    /** More of clip [id], in order; [done] the clip's end. Live talk, as it arrives. */
    fun talk(id: String, cfg: ByteArray?, frames: List<ByteArray>, done: Boolean) {
        val track = talk.computeIfAbsent(id) { Track("talk-$id") }
        if (track.closed.get()) return
        if (track.fed.compareAndSet(false, true)) {
            com.opentune.data.together.JamLog.event("voice", "talk from ${id.substringBefore('/')} is being heard")
        }
        track.enqueue(cfg, frames)
        if (done) {
            talk.remove(id)
            track.finish()
        }
    }

    /** Plays a clip from the chat, or stops the one playing if it's this one's own track. */
    fun play(id: String, cfg: ByteArray, frames: List<ByteArray>) {
        synchronized(noteLock) {
            note?.takeIf { it.key == "note-$id" }?.let {
                it.close()
                note = null
                onPlaying?.invoke(null)
                return
            }
            note?.close()
            val track = Track("note-$id")
            note = track
            onPlaying?.invoke(id)
            track.enqueue(cfg, frames)
            track.finish()
            track.onEnd = {
                synchronized(noteLock) {
                    if (note === track) { note = null; onPlaying?.invoke(null) }
                }
            }
        }
    }

    /** Stops the live talk; the note from the chat plays on. */
    fun stopTalk() {
        talk.values.forEach { it.close() }
        talk.clear()
    }

    /** Stops everything: the talk and the note from the chat. */
    fun stop() {
        stopTalk()
        synchronized(noteLock) {
            note?.close()
            note = null
        }
        onPlaying?.invoke(null)
    }

    /**
     * One clip's own line and queue: pieces wait their turn, each is decoded by the FFmpeg
     * the desktop already plays through and heard through Java Sound.
     */
    private inner class Track(val key: String) {
        val closed = AtomicBoolean(false)
        val fed = AtomicBoolean(false)
        var onEnd: (() -> Unit)? = null
        private val pieces = LinkedBlockingQueue<Piece?>()

        fun enqueue(cfg: ByteArray?, frames: List<ByteArray>) {
            if (frames.isEmpty() || closed.get()) return
            pieces.put(Piece(cfg, frames))
        }

        /** No more will come; the queue drains and the track ends. */
        fun finish() {
            pieces.put(null)
        }

        fun close() {
            if (closed.compareAndSet(false, true)) pieces.put(null)
        }

        init {
            thread(name = "voice-$key") {
                try {
                    while (!closed.get()) {
                        // No timeout here: talk waits between words, and a
                        // listener who timed out between pieces would never
                        // hear the next one — the queue's own end (the null)
                        // is the only thing that ends a track.
                        val piece = pieces.take() ?: break
                        if (piece == null) break
                        playPiece(piece)
                    }
                } finally {
                    runCatching { onEnd?.invoke() }
                }
            }
        }

        private fun playPiece(piece: Piece) {
            val file = try {
                tempAdts(piece.cfg, piece.frames)
            } catch (e: Exception) {
                com.opentune.data.together.JamLog.event("voice", "a piece of talk couldn't be prepared: ${e.javaClass.simpleName}")
                return
            }
            try {
                val grabber = FFmpegFrameGrabber(file)
                try {
                    grabber.start()
                } catch (e: Exception) {
                    com.opentune.data.together.JamLog.event("voice", "a piece of talk wouldn't decode: ${e.javaClass.simpleName}${e.message?.let { m -> " — ${m.take(100)}" } ?: ""}")
                    return
                }
                val format = AudioFormat(RATE.toFloat(), 16, 1, true, false)
                val line: SourceDataLine = try {
                    val l = AudioSystem.getSourceDataLine(format)
                    l.open(format)
                    l.start()
                    l
                } catch (e: Exception) {
                    com.opentune.data.together.JamLog.event("voice", "the room's voice had no line to play through: ${e.javaClass.simpleName}${e.message?.let { m -> " — ${m.take(100)}" } ?: ""}")
                    runCatching { grabber.stop() }
                    runCatching { grabber.release() }
                    return
                }
                try {
                    while (!closed.get()) {
                        val frame = grabber.grab() ?: break
                        val samples = frame.samples as? ShortBuffer ?: continue
                        samples.rewind()
                        val pcm = ByteArray(samples.remaining() * 2)
                        var o = 0
                        while (samples.hasRemaining()) {
                            val s = (samples.get().toFloat() * volume).coerceIn(-32768f, 32767f).toInt()
                            pcm[o++] = (s and 0xFF).toByte()
                            pcm[o++] = ((s shr 8) and 0xFF).toByte()
                        }
                        line.write(pcm, 0, o)
                    }
                } finally {
                    runCatching { line.stop() }
                    runCatching { line.close() }
                    runCatching { grabber.stop() }
                    runCatching { grabber.release() }
                }
            } finally {
                runCatching { file.delete() }
            }
        }
    }

    private class Piece(val cfg: ByteArray?, val frames: List<ByteArray>)
}
