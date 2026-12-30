package com.opentune.data

import android.content.Context
import android.content.SharedPreferences
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/**
 * The last crash, kept on the phone so "Export diagnostics" can include it:
 * a crash otherwise leaves nothing to read once the app is open again. Only
 * the exception and its stack are written, the same as logcat would show.
 *
 * A second copy, `files/crash/ultimo-crash.txt`, carries what a report needs
 * to be read — when, which version of the app, which phone — and is what the
 * app offers to share when it opens again after a crash (see [unseen]).
 */
object CrashLog {
    private var file: File? = null
    private var report: File? = null
    private var prefs: SharedPreferences? = null

    fun install(context: Context) {
        val app = context.applicationContext
        val f = File(app.filesDir, "last-crash.txt")
        file = f
        val kept = File(app.filesDir, "crash/ultimo-crash.txt")
        report = kept
        prefs = app.getSharedPreferences("crash", Context.MODE_PRIVATE)
        val version = runCatching { app.packageManager.getPackageInfo(app.packageName, 0).versionName }.getOrNull()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                val trace = StringWriter().also { error.printStackTrace(PrintWriter(it)) }.toString()
                f.writeText("${java.util.Date()} on ${thread.name}\n${trace.take(MAX_CHARS)}")
                kept.parentFile?.mkdirs()
                kept.writeText(
                    "Mytune se cerró de forma inesperada\n" +
                        "Fecha: " + java.text.SimpleDateFormat.getDateTimeInstance().format(java.util.Date()) + "\n" +
                        "Versión: " + (version ?: "?") + "\n" +
                        "Android " + android.os.Build.VERSION.RELEASE + ", " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL + "\n" +
                        "Hilo: " + thread.name + "\n\n" + trace.take(MAX_CHARS),
                )
            }
            previous?.uncaughtException(thread, error)
        }
    }

    /** The last crash written, or null when there's been none. */
    fun last(): String? = file?.takeIf { it.exists() }?.let { runCatching { it.readText() }.getOrNull() }

    /** The last crash as a file to hand on, or null when there's been none. */
    fun file(): File? = report?.takeIf { it.exists() }

    /**
     * The last crash's text if it hasn't been shown yet since the app opened
     * again: null when there was none, or when [markSeen] already covered it.
     */
    fun unseen(): String? {
        val f = file() ?: return null
        if (prefs?.getLong("shown", -1L) == f.lastModified()) return null
        return runCatching { f.readText() }.getOrNull()
    }

    /** Says the crash shown was seen — shared or closed — so it isn't shown again for that file. */
    fun markSeen() {
        file()?.let { prefs?.edit()?.putLong("shown", it.lastModified())?.apply() }
    }

    private const val MAX_CHARS = 20_000
}
