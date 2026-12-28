package com.opentune.data.together

/**
 * The room's own black box: what happened inside the jam, written down as it
 * happens — what was sent and what came back, what a sticker import found,
 * which host took an upload, what a keyboard refused to give. A problem far
 * away, on another phone, on another network, can then be read back instead
 * of guessed at.
 *
 * One line per thing, tagged and stamped, kept to the last stretch of what's
 * worth sharing (see [event]); what's said never breaks the thing it's said
 * about. The room's settings show the log's weight, empty it, and hand it
 * over as a file — the clipboard cuts long things short, a file doesn't.
 */
object JamLog {

    /** Where the log lives, once [init] has been called; null before, and nothing is said. */
    private var file: java.io.File? = null

    /**
     * How big the log may grow before its oldest half is let go. The phone keeps
     * its 400KB; the computer sets no limit ([Long.MAX_VALUE] or 0 — a whole
     * session's worth, so a problem far back can still be read back), which is
     * the point of the desktop's black box.
     */
    @Volatile var capBytes: Long = 400 * 1024

    /** The stamp every line is written with, its own clock, readable by a person. */
    private val stamp = java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US)

    /** Where the log lives; nothing is said before this. */
    fun init(context: android.content.Context) {
        file = java.io.File(context.filesDir, "jam-log.txt")
    }

    /**
     * Lines not yet on disk. A line used to be a file opened, written and
     * closed — once per thing that happened, and a busy relay could refuse
     * a hundred times a minute: the log was the busiest writer in the room,
     * and flash writes wake the phone. Lines now gather here and go to disk
     * together, every [FLUSH_MS] or [FLUSH_BYTES], whichever comes first
     * (see [event]); anything that reads the file flushes first.
     */
    private val pending = StringBuilder()
    @Volatile private var lastFlushAt = 0L

    private const val FLUSH_MS = 2_000L
    private const val FLUSH_BYTES = 8 * 1024

    /**
     * One thing that happened, said in [text] under [tag] (chat, read, relay,
     * import, upload, gif, keyboard…). Never throws: a log that broke the app
     * it watches would log nothing at all.
     */
    fun event(tag: String, text: String) {
        if (file == null) return
        runCatching {
            synchronized(this) {
                pending.append(stamp.format(java.util.Date())).append("  ").append(tag).append("  ").append(text).append('\n')
                val now = System.currentTimeMillis()
                if (pending.length >= FLUSH_BYTES || now - lastFlushAt >= FLUSH_MS) flushLocked(now)
            }
        }
    }

    /** What's gathered, onto the disk now. */
    fun flush() {
        val f = file ?: return
        runCatching { synchronized(this) { flushLocked(System.currentTimeMillis()) } }
        // The trim below needs the file's real length, so it runs after the write.
        runCatching {
            synchronized(this) {
                if (capBytes in 1 until Long.MAX_VALUE && f.length() > capBytes) {
                    val lines = f.readLines()
                    java.io.PrintWriter(f).use { p -> lines.drop(lines.size / 2).forEach(p::println) }
                }
            }
        }
    }

    /** Writes what's gathered; caller holds the lock. */
    private fun flushLocked(now: Long) {
        val f = file ?: return
        if (pending.isNotEmpty()) {
            java.io.FileWriter(f, true).use { w -> w.write(pending.toString()) }
            pending.setLength(0)
        }
        lastFlushAt = now
    }

    /** The log's own weight, in bytes; 0 when nothing's been said. */
    fun weight(): Long = runCatching { flush(); (file?.length() ?: 0L) + pending.length }.getOrDefault(0L)

    /** Everything said so far, in order; "" when nothing has. */
    fun text(): String = runCatching { flush(); file?.readText() ?: "" }.getOrDefault("")

    /** Forgets everything said so far. */
    fun clear() {
        runCatching {
            synchronized(this) { pending.setLength(0) }
            file?.delete()
        }
    }
}
