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
     * One thing that happened, said in [text] under [tag] (chat, read, relay,
     * import, upload, gif, keyboard…). Never throws: a log that broke the app
     * it watches would log nothing at all.
     */
    fun event(tag: String, text: String) {
        val f = file ?: return
        runCatching {
            synchronized(this) {
                java.io.FileWriter(f, true).use { w -> w.appendLine("${stamp.format(java.util.Date())}  $tag  $text") }
                // Kept to the last stretch: once it outgrows what's worth
                // sharing, the oldest half goes. A log no one will open
                // whole is a log no one will open.
                if (capBytes in 1 until Long.MAX_VALUE && f.length() > capBytes) {
                    val lines = f.readLines()
                    java.io.PrintWriter(f).use { p -> lines.drop(lines.size / 2).forEach(p::println) }
                }
            }
        }
    }

    /** The log's own weight, in bytes; 0 when nothing's been said. */
    fun weight(): Long = runCatching { file?.length() ?: 0L }.getOrDefault(0L)

    /** Everything said so far, in order; "" when nothing has. */
    fun text(): String = runCatching { file?.readText() ?: "" }.getOrDefault("")

    /** Forgets everything said so far. */
    fun clear() {
        runCatching { file?.delete() }
    }
}
