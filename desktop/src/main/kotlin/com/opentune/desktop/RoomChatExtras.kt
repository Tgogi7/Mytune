package com.opentune.desktop

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.opentune.data.together.GifLinks
import com.opentune.data.together.Stickers
import com.opentune.data.together.Together
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.swing.Swing
import org.jetbrains.skia.Image as SkiaImage

/**
 * The room's chat extras: the bubbles that carry more than words — a sticker from the pack, a
 * GIF by its link, a voice note with its play button — and the sheet above the chat's box that
 * picks them: the sticker pack (with its own add-and-remove) and GIF search, page after page,
 * as the phone has them. Everything speaks through the room's own protocol, so what a phone
 * sends shows here the same way, and the other way round.
 */

/** A sticker as sent, drawn from its bytes: base64 to a picture, the size it comes. */
@Composable
internal fun StickerBubble(data: String, modifier: Modifier = Modifier) {
    val bytes = remember(data) { runCatching { java.util.Base64.getDecoder().decode(data) }.getOrNull() }
    if (bytes == null) {
        Text(com.opentune.i18n.Tr.t("sticker"), style = Type.body, color = PageInk.grey, modifier = modifier)
        return
    }
    val bitmap = produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, data) {
        value = runCatching { SkiaImage.makeFromEncoded(bytes).toComposeImageBitmap() }.getOrNull()
    }.value
    if (bitmap == null) {
        Text(com.opentune.i18n.Tr.t("sticker"), style = Type.body, color = PageInk.grey, modifier = modifier)
        return
    }
    Image(bitmap = bitmap, contentDescription = com.opentune.i18n.Tr.t("sticker"), modifier = modifier.heightIn(max = 148.dp).clip(RoundedCornerShape(10.dp)))
}

/** A GIF by its link, moving — as tall as a sticker and no larger, so a chat of them still reads
 * (see [AnimatedGif]: the frames are decoded here, so what arrives for this listener moves
 * exactly as it does on every other screen in the room). */
@Composable
internal fun GifBubble(url: String, modifier: Modifier = Modifier) {
    AnimatedGifBubble(url, modifier)
}

/** A voice note with its play button: one tap hears it, another stops it. */
@Composable
internal fun VoiceNoteBubble(clip: Together.VoiceClip, playing: Boolean, modifier: Modifier = Modifier, onPlay: () -> Unit) {
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        PageRoundButton(if (playing) Glyph.Pause else Glyph.Play, if (playing) "Stop" else com.opentune.i18n.Tr.t("voice note"), solid = true, size = 36.dp, iconSize = 18.dp, onClick = onPlay)
        Column(Modifier.padding(start = 10.dp)) {
            Text(com.opentune.i18n.Tr.t("voice note"), style = Type.body)
            Text("${(clip.ms / 1000).coerceAtLeast(1)}s", style = Type.caption, color = PageInk.grey)
        }
    }
}

/** Which page of the chat's sheet is up: the sticker pack, or GIF search. */
internal enum class ChatSheetKind { Stickers, Gifs }

/**
 * The sheet above the chat's box: the sticker pack and GIF search, one at a time. A tap on a
 * sticker or a GIF sends it as its own line; the pack's own pictures can be added from the
 * computer and taken out again.
 */
@Composable
internal fun ChatSheetPanel(kind: ChatSheetKind, onSticker: (String) -> Unit, onGif: (String) -> Unit, onClose: () -> Unit) {
    val shape = RoundedCornerShape(14.dp)
    Column(Modifier.fillMaxWidth().height(300.dp).clip(shape).background(quaternaryFill()).padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (kind == ChatSheetKind.Stickers) "Stickers" else "GIFs",
                style = PageType.small.copy(fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold),
                color = PageInk.text,
                modifier = Modifier.weight(1f),
            )
            PageIconButton(Glyph.Close, "Close", size = 34.dp, iconSize = 16.dp, onClick = onClose)
        }
        Spacer(Modifier.height(10.dp))
        when (kind) {
            ChatSheetKind.Stickers -> StickerSheet(onSticker)
            ChatSheetKind.Gifs -> GifSheet(onGif)
        }
    }
}

/**
 * The computer's own sticker pack: a grid of what it holds, a tap sends one, pictures from
 * the disk can be brought in, and what's there can be taken out.
 */
@Composable
private fun StickerSheet(onSticker: (String) -> Unit) {
    val pack by Stickers.stickers.collectAsState()
    val scope = rememberCoroutineScope()
    var importing by remember { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                if (pack.isEmpty()) "The pack is empty: bring pictures in and they travel inside the message, never past a server."
                else "${pack.size} in the pack · tap one to send it",
                style = PageType.small, color = PageInk.grey, modifier = Modifier.weight(1f),
            )
            PageButton("Add pictures", enabled = !importing) {
                importing = true
                scope.launch(Dispatchers.IO) {
                    runCatching { importStickersFromDisk() }
                    importing = false
                }
            }
        }
        if (pack.isEmpty()) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("No stickers yet", style = PageType.cardLine, color = PageInk.grey)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(84.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                items(pack, key = { it.id }) { s ->
                    StickerCell(s.id, onSend = onSticker)
                }
            }
        }
    }
}

/** One sticker of the pack: what it holds, a tap sends it, a hover offers it out. */
@Composable
private fun StickerCell(id: String, onSend: (String) -> Unit) {
    val bytes by produceState<ByteArray?>(null, id) { value = Stickers.bytes(id) }
    val bitmap = remember(bytes) { bytes?.let { runCatching { SkiaImage.makeFromEncoded(it).toComposeImageBitmap() }.getOrNull() } }
    val source = remember { MutableInteractionSource() }
    val hovered by source.collectIsHoveredAsState()
    Box(
        Modifier.aspectRatio(1f).clip(RoundedCornerShape(10.dp)).background(PageInk.field).hoverable(source)
            .clickable(interactionSource = source, indication = null) {
                bytes?.let { onSend(java.util.Base64.getEncoder().encodeToString(it)) }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(bitmap = bitmap, contentDescription = com.opentune.i18n.Tr.t("sticker"), contentScale = ContentScale.Fit, modifier = Modifier.fillMaxSize().padding(8.dp))
        } else {
            Icon(Glyph.Grid, null, tint = PageInk.grey, modifier = Modifier.size(24.dp))
        }
        if (hovered) {
            PageIconButton(
                Glyph.Delete, "Remove", size = 24.dp, iconSize = 13.dp,
                modifier = Modifier.align(Alignment.TopEnd).padding(3.dp),
            ) { Stickers.remove(Stickers.Sticker(id, 0)) }
        }
    }
}

/**
 * Pictures picked off the disk into the pack: the same walk a folder import makes, over a
 * copy of what was picked, so the pack's own rules — squeezed small, never twice — apply.
 */
private suspend fun importStickersFromDisk(): Int {
    val chooser = javax.swing.JFileChooser()
    chooser.isMultiSelectionEnabled = true
    chooser.fileSelectionMode = javax.swing.JFileChooser.FILES_ONLY
    chooser.fileFilter = javax.swing.filechooser.FileNameExtensionFilter("Pictures", "png", "jpg", "jpeg", "gif", "webp")
    val chosen = kotlinx.coroutines.withContext(Dispatchers.Swing) {
        if (chooser.showOpenDialog(null) == javax.swing.JFileChooser.APPROVE_OPTION) chooser.selectedFiles.toList() else emptyList()
    }
    if (chosen.isEmpty()) return 0
    val ctx = Together.context() ?: return 0
    val temp = kotlin.io.path.createTempDirectory("stickers").toFile()
    try {
        chosen.forEach { f -> runCatching { f.copyTo(java.io.File(temp, f.name)) } }
        return Stickers.importFolder(ctx, temp.absolutePath)
    } finally {
        runCatching { temp.deleteRecursively() }
    }
}

/**
 * GIF search: a word or two brings the first page, the grid carries page after page as it
 * fills, and a tap sends the one it landed on.
 */
@Composable
private fun GifSheet(onGif: (String) -> Unit) {
    var query by remember { mutableStateOf("") }
    var gifs by remember { mutableStateOf(listOf<String>()) }
    var next by remember { mutableStateOf<String?>(null) }
    var searching by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val grid = rememberLazyGridState()

    fun load(more: Boolean) {
        if (searching) return
        searching = true
        scope.launch {
            // The token this page is asked with: the last one's for more of it,
            // none for a search that starts over (so the last search's token
            // can't be mistaken for this one's, and end it after a page).
            val before = if (more) next else null
            val page = GifLinks.searchPage(query.ifBlank { "hi" }, before)
            // A fresh search starts from nothing, so nothing of the search
            // before it can be mistaken for a picture this one already showed.
            if (!more) gifs = emptyList()
            val fresh = (page?.gifs ?: emptyList()).filter { it !in gifs }
            gifs = gifs + fresh
            com.opentune.data.together.JamLog.event("gif", "the picker's page " + (if (more) "after " + before + ": " else "first: ") + "${(page?.gifs ?: emptyList()).size} came, ${fresh.size} new (${gifs.size} shown)${if (page?.next == null) ", the last of it" else ""}")
            // A page that brought nothing new, or whose token came back the one
            // it was asked with, is the search's end: asking again would only
            // show the same GIFs over again.
            next = if (fresh.isNotEmpty() && page?.next != null && page.next != before) page.next else null
            searching = false
        }
    }

    LaunchedEffect(query) { load(more = false) }
    // The grid's own reach: when the end comes into sight, the next page is already on its way.
    LaunchedEffect(next, searching) {
        snapshotFlow { grid.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1 }
            .collect { last ->
                if (next != null && !searching && gifs.isNotEmpty() && last >= gifs.size - 2) load(more = true)
            }
    }

    Column(Modifier.fillMaxSize()) {
        PageSearchField(
            query, { query = it }, "Search GIFs", Modifier.fillMaxWidth(), icon = false,
            onEnter = { load(more = false) },
        )
        Spacer(Modifier.height(8.dp))
        if (gifs.isEmpty() && !searching) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text("Type a word or two — GIFs come from Tenor, sent as links only.", style = PageType.small, color = PageInk.grey)
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(120.dp),
                state = grid,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f).fillMaxWidth(),
            ) {
                items(gifs) { url ->
                    val source = remember { MutableInteractionSource() }
                    val hovered by source.collectIsHoveredAsState()
                    // Moving, as it moves in the chat (see [AnimatedGif]): a still
                    // frame showed a picture there was no way to tell apart until
                    // it was sent.
                    Box(
                        Modifier.aspectRatio(1.3f).clip(RoundedCornerShape(8.dp))
                            .background(if (hovered) PageInk.hover else PageInk.field)
                            .hoverable(source)
                            .clickable(interactionSource = source, indication = null) { onGif(url) },
                    ) {
                        AnimatedGif(url, Modifier.fillMaxSize(), contentDescription = "GIF")
                    }
                }
                if (searching) item {
                    Box(Modifier.aspectRatio(1.3f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("…", style = PageType.cardTitle, color = PageInk.grey)
                    }
                }
            }
        }
    }
}
