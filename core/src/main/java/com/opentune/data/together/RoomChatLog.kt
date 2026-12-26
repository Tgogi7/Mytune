package com.opentune.data.together

import android.content.Context
import com.opentune.data.together.Together.ChatLine
import java.io.File
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * A room's chat, kept on this phone. Relays don't keep messages, so when a
 * phone is thrown out of the app — killed, restarted, the room quietly
 * rejoining — the only memory of what was said is this file. It comes back
 * with the room, so a conversation isn't lost to a dead process.
 *
 * Only what a message carries stays: text, a sticker, a GIF's link. A voice
 * note is its sound, and frames of it don't fit a line of a file worth
 * keeping; those are heard and gone, as they always were.
 */
internal class RoomChatLog(context: Context, tag: String) {

    @Serializable
    private data class Line(
        val name: String,
        val text: String,
        val mine: Boolean,
        val system: Boolean,
        val at: Long,
        val fromId: String? = null,
        val sticker: String? = null,
        val gif: String? = null,
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val file: File

    init {
        // The tag is a hex string, but a file name shouldn't trust it blindly.
        val safe = tag.map { if (it.isLetterOrDigit()) it else '_' }.joinToString("")
        val dir = File(context.getDir("together_chat", Context.MODE_PRIVATE), safe)
        dir.mkdirs()
        file = File(dir, "chat.jsonl")
    }

    /** The room's last [cap] lines, oldest first, as they'll be shown again. */
    @Synchronized fun load(cap: Int): List<ChatLine> {
        val lines = readAll()
        return lines.takeLast(cap).map {
            ChatLine(it.name, it.text, it.mine, it.system, it.at, it.fromId, sticker = it.sticker, gif = it.gif)
        }
    }

    /** Puts [line] at the end of what's kept; voice doesn't stay. */
    @Synchronized fun append(line: ChatLine) {
        if (line.voice != null) return
        val dto = Line(line.name, line.text, line.mine, line.system, line.at, line.fromId, line.sticker, line.gif)
        runCatching { file.appendText(json.encodeToString(dto) + "\n") }
        trim()
    }

    /** The conversation is over for good: nothing to come back to. */
    @Synchronized fun clear() {
        runCatching { file.delete() }
    }

    private fun readAll(): List<Line> {
        if (!file.isFile) return emptyList()
        val out = mutableListOf<Line>()
        runCatching {
            file.forEachLine { s ->
                if (s.isNotBlank()) json.decodeFromString(Line.serializer(), s).let(out::add)
            }
        }
        return out
    }

    /** Keeps the file from growing past what could ever be shown again. */
    private fun trim() {
        if (!file.isFile || file.length() < 512 * 1024) return
        val kept = readAll().takeLast(ROOM_KEPT)
        runCatching {
            val tmp = File(file.parentFile, file.name + ".tmp")
            tmp.bufferedWriter().use { w -> kept.forEach { w.write(json.encodeToString(it) + "\n") } }
            if (tmp.renameTo(file)) return
            tmp.delete()
        }
    }

    private companion object {
        const val ROOM_KEPT = 150
    }
}
