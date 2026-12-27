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
        val id: String = "",
        val sticker: String? = null,
        val gif: String? = null,
    )

    private val json = Json { ignoreUnknownKeys = true }
    private val file: File
    private val seenFile: File

    init {
        // The tag is a hex string, but a file name shouldn't trust it blindly.
        val safe = tag.map { if (it.isLetterOrDigit()) it else '_' }.joinToString("")
        val dir = File(context.getDir("together_chat", Context.MODE_PRIVATE), safe)
        dir.mkdirs()
        file = File(dir, "chat.jsonl")
        seenFile = File(dir, "seen.txt")
    }

    /** The room's last [cap] lines, oldest first, as they'll be shown again. */
    @Synchronized fun load(cap: Int): List<ChatLine> {
        val lines = readAll()
        return lines.takeLast(cap).map {
            ChatLine(it.name, it.text, it.mine, it.system, it.at, it.fromId, id = it.id, sticker = it.sticker, gif = it.gif)
        }
    }

    /** Our own lines said to be on someone's screen (see [Msg.Read]); kept so
     * a restart doesn't un-read them. */
    @Synchronized fun seen(ids: List<String>) {
        if (ids.isEmpty()) return
        runCatching { seenFile.appendText(ids.joinToString("\n", postfix = "\n")) }
    }

    /** What [seen] has said, still about lines the chat remembers. */
    @Synchronized fun loadSeen(): Set<String> {
        val live = readAll().takeLast(ROOM_KEPT).filter { it.mine }.map { it.id }.toSet()
        if (!seenFile.isFile) return emptySet()
        val all = runCatching { seenFile.readLines().filter { it.isNotEmpty() } }.getOrDefault(emptyList())
        return all.filter { it in live }.toSet()
    }

    /** Puts [line] at the end of what's kept; voice doesn't stay. */
    @Synchronized fun append(line: ChatLine) {
        if (line.voice != null) return
        val dto = Line(line.name, line.text, line.mine, line.system, line.at, line.fromId, line.id, line.sticker, line.gif)
        runCatching { file.appendText(json.encodeToString(dto) + "\n") }
        trim()
    }

    /** The conversation is over for good: nothing to come back to. */
    @Synchronized fun clear() {
        runCatching { file.delete() }
        runCatching { seenFile.delete() }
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
