package com.opentune.desktop

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import com.opentune.ui.theme.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.opentune.data.isYouTubeId
import com.opentune.data.model.ShelfItem
import com.opentune.data.model.Song
import com.opentune.data.settings.AppSettings
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Opens a page from anywhere in the window: an artist or album ([ShelfItem]), a playlist, a mood. */
internal val LocalOpen = staticCompositionLocalOf<(Any) -> Unit> { {} }

/** A short line at the bottom of the window saying what just happened: "Playing next", "Link copied". */
internal object Notice {
    private val _shown = MutableStateFlow<Pair<String, Long>?>(null)
    val shown: StateFlow<Pair<String, Long>?> = _shown.asStateFlow()
    fun show(text: String) { _shown.value = text to System.nanoTime() }
    fun clear(which: Pair<String, Long>) { _shown.compareAndSet(which, null) }
}

@Composable
internal fun NoticePill(modifier: Modifier = Modifier) {
    val shown by Notice.shown.collectAsState()
    LaunchedEffect(shown) { shown?.let { delay(2_200); Notice.clear(it) } }
    val last = rememberLast(shown)
    AnimatedVisibility(
        shown != null, modifier,
        enter = fadeIn(Motion.fade(160)) + slideInVertically(Motion.soft()) { it / 2 },
        exit = fadeOut(Motion.fade(200)) + slideOutVertically { it / 3 },
    ) {
        Text(
            last?.first.orEmpty(),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.inverseOnSurface,
            modifier = Modifier.shadow(12.dp, CircleShape).clip(CircleShape)
                .background(MaterialTheme.colorScheme.inverseSurface).padding(horizontal = 18.dp, vertical = 10.dp),
        )
    }
}

/**
 * One thing to do with a song, in the right-click menu and the ⋯ menu alike. [group] puts it
 * with its kind (playing, keeping, going to), and the menus draw a hairline between groups.
 */
internal data class SongAction(val label: String, val icon: ImageVector, val group: Int = 0, val run: () -> Unit)

/**
 * What can be done with [song], as on the phone and the web player: play it next or last,
 * a radio from it, like it, add it to a playlist, go to its artist or album, copy its link.
 * [queueIndex] is its place when it's a row of the queue, which adds moving and removing it.
 */
@Composable
internal fun songActions(song: Song, queueIndex: Int? = null, onAddToPlaylist: () -> Unit): List<SongAction> {
    val open = LocalOpen.current
    val openArtist = rememberOpenArtist()
    val openAlbum = rememberOpenAlbum()
    val liked by LikedSongs.ids.collectAsState()
    val queue by Player.queue.collectAsState()
    val index by Player.index.collectAsState()
    val isLiked = song.videoId in liked
    val youTube = isYouTubeId(song.videoId)
    val room by com.opentune.data.together.Together.room.collectAsState()
    val rm = room
    // A room on: its queue takes every add, so what lands in it says who put it
    // there (the phone's own tags) — a guest's pick is the host's to place, and
    // the host's own pick says the host. Playing next does the same, one place
    // ahead, rather than into a queue of one listener's own the room never sees.
    val inRoom = rm != null && rm.phase == com.opentune.data.together.Together.Phase.Live
    return buildList {
        if (queueIndex == null) {
            if (inRoom) {
                add(SongAction("Add to the room's queue", Glyph.People) {
                    if (com.opentune.data.together.Together.suggest(song)) Notice.show("Added to the room")
                })
                add(SongAction("Play next in the room", Glyph.PlayList) {
                    if (com.opentune.data.together.Together.suggestNext(song)) Notice.show("Playing next in the room")
                })
            } else {
                add(SongAction("Play next", Glyph.PlayList) { Player.playNext(listOf(song)); Notice.show("Playing next") })
                add(SongAction("Add to queue", Glyph.Queue) { Player.addToQueue(listOf(song)); Notice.show("Added to queue") })
            }
        } else if (queueIndex != index) {
            if (inRoom && rm?.following == true) {
                // Following a room: the queue belongs to it; moving and taking
                // out are the room's own (its host places them for everyone).
                add(SongAction("Remove from the room's queue", Glyph.Close) {
                    com.opentune.data.together.Together.room.value?.queue?.getOrNull(queueIndex - index - 1)?.let {
                        com.opentune.data.together.Together.removeSong(it)
                    }
                })
            } else {
                add(SongAction("Play", Glyph.Play) { Player.playAt(queueIndex) })
                if (queueIndex != index + 1) add(SongAction("Play next", Glyph.PlayList) {
                    Player.move(queueIndex, if (queueIndex < index) index else index + 1)
                })
                if (queueIndex > 0) add(SongAction("Move up", Glyph.ArrowUp) { Player.move(queueIndex, queueIndex - 1) })
                if (queueIndex < queue.lastIndex) add(SongAction("Move down", Glyph.ArrowDown) { Player.move(queueIndex, queueIndex + 1) })
                add(SongAction("Remove from queue", Glyph.Close) { Player.removeAt(queueIndex) })
            }
        }
        if (youTube && !inRoom) add(SongAction("Start radio", Glyph.Radio, 0) { Player.startRadio(song); Notice.show("Radio from ${song.title}") })
        add(
            if (isLiked) SongAction("Remove from Liked songs", Glyph.HeartFilled, 1) { Library.setLiked(song, false) }
            else SongAction("Like", Glyph.Heart, 1) { Library.setLiked(song, true) },
        )
        add(SongAction("Add to playlist…", Glyph.ListAdd, 1, onAddToPlaylist))
        // Found first when the song doesn't carry its artist's or album's id (see SongLinks).
        if (song.artistId?.startsWith("UC") == true || (youTube && song.artist.isNotBlank())) {
            add(SongAction("Go to artist", Glyph.Person, 2) { openArtist(song, null) })
        }
        if (song.albumId != null || youTube) {
            add(SongAction("Go to album", Glyph.Album, 2) { openAlbum(song) })
        }
        if (youTube) add(SongAction("Comments", Glyph.Comments, 3) { Comments.open(song) })
        if (youTube) add(SongAction("Copy link", Glyph.Link, 3) {
            copyText("https://music.youtube.com/watch?v=${song.videoId}")
            Notice.show("Link copied")
        })
    }
}

internal fun copyText(text: String) {
    runCatching {
        java.awt.Toolkit.getDefaultToolkit().systemClipboard.setContents(java.awt.datatransfer.StringSelection(text), null)
    }
}

/**
 * [content] with [song]'s actions in the web player's menu on a right click, opening at the
 * pointer, or from the keyboard with the menu key or Shift+F10 while the row has focus; and the
 * add-to-playlist menu they can open, in the same place.
 */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
@Composable
internal fun SongContextMenu(song: Song, queueIndex: Int? = null, content: @Composable () -> Unit) {
    var adding by remember { mutableStateOf(false) }
    var at by remember { mutableStateOf<IntOffset?>(null) }
    var place by remember { mutableStateOf(IntOffset.Zero) }
    var box by remember { mutableStateOf(androidx.compose.ui.unit.IntSize.Zero) }
    val actions = songActions(song, queueIndex) { adding = true }
    Box(
        Modifier.onSizeChanged { box = it }
            .onPointerEvent(PointerEventType.Press) { e ->
                if (e.buttons.isSecondaryPressed) {
                    val p = e.changes.first().position
                    at = IntOffset(p.x.roundToInt(), p.y.roundToInt())
                    place = at!!
                    e.changes.forEach { it.consume() }
                }
            }
            .onKeyEvent { e ->
                val asked = e.type == KeyEventType.KeyDown && (e.key == Key.Menu || (e.isShiftPressed && e.key == Key.F10))
                if (asked) { at = IntOffset(box.width / 2, box.height / 2); place = at!! }
                asked
            },
    ) {
        content()
        at?.let { point ->
            WebMenu(MenuAnchor.At(point), onDismiss = { at = null }, label = song.title) { SongActionItems(actions) }
        }
        AddToPlaylistMenu(song, adding, at = place) { adding = false }
    }
}

/** A song's actions as menu items, with a hairline between playing, keeping and going to. */
@Composable
private fun SongActionItems(actions: List<SongAction>) {
    actions.forEachIndexed { i, a ->
        if (i > 0 && a.group != actions[i - 1].group) WebMenuSeparator()
        WebMenuItem(a.label, a.icon, onClick = a.run)
    }
}

/** The ⋯ button on a row ([vertical]: ⋮), opening the same actions as a right click, under it at its right edge. */
@Composable
internal fun SongMoreButton(song: Song, queueIndex: Int? = null, size: androidx.compose.ui.unit.Dp = 32.dp, vertical: Boolean = false) {
    var open by remember { mutableStateOf(false) }
    var adding by remember { mutableStateOf(false) }
    val actions = songActions(song, queueIndex) { adding = true }
    Box {
        if (vertical) PageIconButton(Glyph.MoreVertical, "More options for ${song.title}", iconSize = 22.dp, size = size) { open = true }
        else HoverIcon(Glyph.More, "More options for ${song.title}", size = size, iconSize = 19.dp) { open = true }
        if (open) WebMenu(MenuAnchor.BelowEnd, onDismiss = { open = false }, label = song.title) { SongActionItems(actions) }
        AddToPlaylistMenu(song, adding) { adding = false }
    }
}

/**
 * The queue as it can be changed: the song playing, then what's next, each row dragged by
 * its handle to a new place, or moved, played next or removed from its menu; Clear empties
 * what's next, and AutoPlay keeps the music going when it runs out.
 */
@Composable
internal fun QueueList(queue: List<Song>, index: Int, header: Boolean = true) {
    val ui by AppSettings.playback.collectAsState()
    val playingNow by Player.playing.collectAsState()
    val rowHeight = 64.dp
    val rowPx = with(LocalDensity.current) { rowHeight.toPx() }
    var dragging by remember { mutableIntStateOf(-1) }
    var dragOffset by remember { mutableFloatStateOf(0f) }
    // The queue's own selection, whose bar plays songs next, moves them to the end or takes them out.
    val selection = rememberOwnSelection(forQueue = true)
    Box(Modifier.fillMaxSize()) {
    androidx.compose.runtime.CompositionLocalProvider(LocalSongSelection provides selection) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(top = 4.dp, bottom = LocalPageBottom.current + if (selection.active) 88.dp else 0.dp)) {
        if (header) item(key = "head") {
            Row(Modifier.padding(horizontal = 16.dp, vertical = 4.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Up next", style = Type.title3)
                    val left = (queue.size - index - 1).coerceAtLeast(0)
                    Text(if (left == 1) "1 song after this one" else "$left songs after this one",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text("AutoPlay", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(8.dp))
                Switch(ui.autoplay, onCheckedChange = { AppSettings.setAutoplay(it) })
                Spacer(Modifier.width(8.dp))
                TextButton(onClick = { Player.clearUpcoming(); Notice.show("Queue cleared") }, enabled = index < queue.lastIndex) { Text("Clear") }
            }
        }
        itemsIndexed(queue, key = { i, s -> "$i:${s.videoId}" }) { i, song ->
            val isCurrent = i == index
            val hover = remember { MutableInteractionSource() }
            val hovered by hover.collectIsHoveredAsState()
            val lifted = dragging == i
            val pick = rememberRowPick(queue, i)
            val picked = pick?.picked == true
            SongContextMenu(song, queueIndex = i) {
                Row(
                    Modifier.zIndex(if (lifted) 1f else 0f)
                        .graphicsLayer { if (lifted) { translationY = dragOffset; shadowElevation = 16f } }
                        .padding(horizontal = 8.dp).fillMaxWidth().height(rowHeight)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (picked) keyColour().copy(alpha = 0.16f) else androidx.compose.ui.graphics.Color.Transparent)
                        .hoverWash(hover, RoundedCornerShape(12.dp))
                        .then(pick?.capture ?: Modifier)
                        .clickable(interactionSource = hover, indication = null) { pick?.click { Player.playAt(i) } ?: Player.playAt(i) }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    if (pick != null) PickSlot(pick, song.title, hover)
                    Box(contentAlignment = Alignment.Center) {
                        Cover(song.thumbnailUrl, 48.dp, MaterialTheme.shapes.small)
                        if (isCurrent) Box(Modifier.size(48.dp).clip(MaterialTheme.shapes.small)
                            .background(androidx.compose.ui.graphics.Color.Black.copy(alpha = 0.45f)), contentAlignment = Alignment.Center) { PlayingBars(playingNow) }
                    }
                    Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                        Text(song.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge,
                            color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        Text(listOfNotNull(song.artist.takeIf { it.isNotBlank() }, song.durationText).joinToString(" • "),
                            maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(Modifier.graphicsLayer { alpha = if (hovered || lifted) 1f else 0f }, verticalAlignment = Alignment.CenterVertically) {
                        SongMoreButton(song, queueIndex = i, size = 30.dp)
                        if (!isCurrent) HoverIcon(Glyph.Close, "Remove", size = 30.dp, iconSize = 17.dp) { Player.removeAt(i) }
                    }
                    // Dragged by its handle: let go, and the song takes the place it's over.
                    Icon(
                        Glyph.GripVertical, "Drag to reorder",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(28.dp).padding(4.dp).pointerInput(i, queue.size) {
                            detectDragGestures(
                                onDragStart = { dragging = i; dragOffset = 0f },
                                onDragEnd = {
                                    val to = (i + (dragOffset / rowPx).roundToInt()).coerceIn(0, queue.lastIndex)
                                    dragging = -1; dragOffset = 0f
                                    if (to != i) Player.move(i, to)
                                },
                                onDragCancel = { dragging = -1; dragOffset = 0f },
                            ) { change, amount -> change.consume(); dragOffset += amount.y }
                        },
                    )
                }
            }
        }
    }
    }
    SelectionBar(selection, Modifier.align(Alignment.BottomCenter))
    }
}

/** The Up next page: the queue at the width of a page. */
@Composable
internal fun QueuePage(queue: List<Song>, index: Int) {
    // Following a room, the page shows the room's own queue — the same one the
    // room's page and the side panel show, with each song's who-put-it-there
    // tag — so everywhere that says "what plays next" says the same thing (see
    // [UpNextPanel]).
    val room by com.opentune.data.together.Together.room.collectAsState()
    val rm = room
    if (rm != null && rm.following && rm.phase == com.opentune.data.together.Together.Phase.Live) {
        Column(Modifier.fillMaxSize().padding(top = LocalPageTop.current)) {
            Text("Up next", style = Type.title1, color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.padding(horizontal = GUTTER).padding(top = 26.dp))
            Text(
                "The room's own queue, as everyone in it sees it. Only ${rm.hostName ?: "the host"} and those let to control it can change the order.",
                style = Type.callout, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = GUTTER, vertical = 6.dp),
            )
            Box(Modifier.padding(horizontal = GUTTER - 16.dp).widthIn(max = 960.dp).fillMaxSize()) {
                Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
                    rm.queue.forEachIndexed { n, t ->
                        Row(
                            Modifier.fillMaxWidth().height(55.dp).padding(horizontal = 12.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(Modifier.size(40.dp).clip(RoundedCornerShape(6.dp)).background(MaterialTheme.colorScheme.surfaceContainerHighest)) {
                                CoverFill(t.thumb, Modifier.fillMaxSize())
                            }
                            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                                Text(t.title, style = Type.bodyEmph, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(t.artist, style = Type.callout, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    if (!t.by.isNullOrBlank()) {
                                        Spacer(Modifier.width(6.dp))
                                        Box(Modifier.clip(CircleShape).background(avatarColour(t.by)).padding(horizontal = 6.dp, vertical = 1.dp)) {
                                            Text(t.by, style = Type.caption, color = androidx.compose.ui.graphics.Color(0xFF0B0B10), maxLines = 1)
                                        }
                                    }
                                }
                            }
                            if (t.length != null) Text(t.length, style = Type.callout, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        return
    }
    Column(Modifier.fillMaxSize().padding(top = LocalPageTop.current)) {
        if (queue.isEmpty()) {
            Message("The queue is empty", "Play something, or add songs to the queue from any song's menu.", icon = Glyph.Queue)
        } else {
            Box(Modifier.padding(horizontal = GUTTER - 16.dp).widthIn(max = 960.dp).fillMaxSize()) { QueueList(queue, index) }
        }
    }
}

/**
 * For a list's own ⋯ menu, a round button beside its Play: everything in it played next, at the
 * end of the queue, or its link copied; then [more], what else the list allows (rename, delete).
 */
@Composable
internal fun ListMoreButton(songs: List<Song>, link: String?, size: androidx.compose.ui.unit.Dp = 36.dp, more: (@Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit)? = null) {
    var open by remember { mutableStateOf(false) }
    val room by com.opentune.data.together.Together.room.collectAsState()
    val rm = room
    // A room on: the list goes to its queue, song by song, each saying who put
    // it there (see [songActions]); no listener's own queue fills behind it.
    val inRoom = rm != null && rm.phase == com.opentune.data.together.Together.Phase.Live
    Box {
        PageRoundButton(Glyph.More, "More options", size = size, iconSize = 16.dp, enabled = songs.isNotEmpty() || link != null || more != null) { open = true }
        if (open) WebMenu(MenuAnchor.BelowEnd, onDismiss = { open = false }, label = "More options") {
            WebMenuItem("Play next", Glyph.PlayList, enabled = songs.isNotEmpty()) {
                if (inRoom) songs.forEach { com.opentune.data.together.Together.suggestNext(it) }
                else Player.playNext(songs)
                Notice.show(if (inRoom) "Playing next in the room" else "Playing next")
            }
            WebMenuItem("Add to queue", Glyph.Queue, enabled = songs.isNotEmpty()) {
                if (inRoom) songs.forEach { com.opentune.data.together.Together.suggest(it) }
                else Player.addToQueue(songs)
                Notice.show(if (inRoom) "Added to the room" else "Added to queue")
            }
            if (link != null) {
                WebMenuSeparator()
                WebMenuItem("Copy link", Glyph.Link) { copyText(link); Notice.show("Link copied") }
            }
            if (more != null) {
                WebMenuSeparator()
                more()
            }
        }
    }
}

/** The mouse wheel over a volume control turns it up and down, as on the web player. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
internal fun Modifier.volumeWheel(): Modifier = this.onPointerEvent(androidx.compose.ui.input.pointer.PointerEventType.Scroll) { e ->
    val dy = e.changes.firstOrNull()?.scrollDelta?.y ?: return@onPointerEvent
    Player.setVolume(Player.volume.value - dy * 0.04)
}
