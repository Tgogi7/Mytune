package com.opentune.ui.together

import com.opentune.ui.theme.AppShapes

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.ui.semantics.selected
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.draw.shadow
import kotlin.math.roundToInt
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import com.opentune.ui.theme.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import com.opentune.ui.theme.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.material3.Switch
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.foundation.focusable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.constrainHeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.offset
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.opentune.data.settings.AppSettings
import com.opentune.data.together.GifLinks
import com.opentune.data.together.JamLog
import com.opentune.data.together.Member
import com.opentune.data.together.RoomCode
import com.opentune.data.together.Stickers
import com.opentune.data.together.Together
import com.opentune.data.together.Track
import com.opentune.ui.KeepChromeOut
import com.opentune.ui.components.Artwork
import com.opentune.ui.components.GlassPage
import com.opentune.ui.components.PageHeader
import com.opentune.ui.components.RowDivider
import com.opentune.ui.components.SectionHeader
import com.opentune.ui.components.ToggleRow
import com.opentune.ui.components.glass
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.vectorResource
import com.opentune.ui.theme.AppIcons

/**
 * Listen together: start a room or join one by code, then see who's in,
 * what's playing, and chat. [code] fills in the join box, from an invite link.
 */
@Composable
fun TogetherScreen(contentPadding: PaddingValues, code: String?, onBack: () -> Unit) {
    val room by Together.room.collectAsState()
    val r = room
    var handled by rememberSaveable(code) { mutableStateOf(false) }
    var switchRoom by rememberSaveable(code) { mutableStateOf(false) }
    val invite = RoomCode.parse(code)
    val inviteName = Together.savedName.ifBlank { com.opentune.data.account.AccountStore.account.value?.name.orEmpty() }
    LaunchedEffect(code) {
        if (!handled && invite != null) {
            handled = true
            if (r != null && r.code != invite) switchRoom = true
        }
    }
    if (switchRoom && invite != null) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { switchRoom = false },
            title = { com.opentune.ui.components.FrostBehind(enabled = !com.opentune.data.settings.AppSettings.ui.collectAsState().value.reduceBlur); Text("Join the invited room?") },
            text = { Text("This leaves your current room.") },
            confirmButton = { androidx.compose.material3.TextButton(onClick = {
                switchRoom = false
                Together.join(invite, inviteName.ifBlank { "Listener" })
            }) { Text("Join room") } },
            dismissButton = { androidx.compose.material3.TextButton(onClick = { switchRoom = false }) { Text("Stay here") } },
        )
    }
    // A new room stays on the Start button, as a spinner, until a relay
    // answers (or a few seconds pass), so the room opens ready to share,
    // with its invite on top.
    val still = AppSettings.ui.collectAsState().value.reduceAnimation
    var opening by rememberSaveable { mutableStateOf(false) }
    var inviteFor by rememberSaveable { mutableStateOf<String?>(null) }
    LaunchedEffect(opening) {
        if (!opening) return@LaunchedEffect
        val since = System.currentTimeMillis()
        withTimeoutOrNull(OPENING_MAX_MS) { Together.room.first { it == null || it.phase != Together.Phase.Connecting } }
        // Long enough to see what happened, when the relays answer at once.
        if (!still) delay((OPENING_MIN_MS - (System.currentTimeMillis() - since)).coerceAtLeast(0))
        val now = Together.room.value
        if (now != null && now.hosting) inviteFor = now.code.raw
        opening = false
    }
    // Both pages scroll behind the dock and stop short of it; the room's
    // island sits on top of the dock.
    if (r == null || (opening && r.hosting)) {
        StartRoom(code, onBack, contentPadding, opening = opening && r != null, onStart = { name ->
            opening = Together.create(name) != null
        })
    } else {
        RoomView(r, onBack, contentPadding, openInvite = inviteFor == r.code.raw)
    }
}

/** The longest a new room waits on the Start button for a relay, and the shortest it shows there. */
private const val OPENING_MAX_MS = 5_000L
private const val OPENING_MIN_MS = 700L

@Composable
internal fun StartRoom(
    code: String?,
    onBack: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    opening: Boolean = false,
    onStart: (name: String) -> Unit = { Together.create(it) },
) {
    val invite = remember(code) { RoomCode.parse(code) }
    var name by rememberSaveable {
        mutableStateOf(Together.savedName.ifBlank {
            com.opentune.data.account.AccountStore.account.value?.name.orEmpty()
        }.ifBlank { if (invite != null) "Listener" else "" })
    }
    var typed by rememberSaveable(code) { mutableStateOf(invite?.raw ?: "") }
    var shake by remember { mutableIntStateOf(0) }
    var turnedAway by remember { mutableStateOf(false) }
    val parsed = if (invite != null) invite else CodeEntry.code(typed)
    val canJoin = parsed != null && name.isNotBlank() && !opening
    val join = { parsed?.let { Together.join(it, name) } }
    // One task at a time: start a room or join one. An invite opens straight on joining.
    var joining by rememberSaveable { mutableStateOf(false) }
    val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
    val context = LocalContext.current
    val paste: () -> Unit = {
        val text = clipboard.getText()?.text.orEmpty()
        if (text.isBlank()) com.opentune.data.Pills.info(com.opentune.i18n.Tr.t("Nothing to paste"), context)
        else {
            val edit = CodeEntry.accept("", text)
            if (edit.raw.isEmpty() || edit.rejected && CodeEntry.code(edit.raw) == null) { turnedAway = true; shake++ }
            else { typed = edit.raw; turnedAway = false }
        }
    }
    LazyColumn(Modifier.fillMaxSize(), contentPadding = contentPadding) {
        item { PageHeader(if (invite != null) "You’re invited" else "Listen together", onBack = onBack) }
        item {
            Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Hero(height = 148.dp)
                Text(
                    if (invite != null) "Listen with your friends in NepTune. Tap Join when you’re ready."
                    else "Start a room and friends hear what you play, in step, on their own phones. Or join a friend's room with their code.",
                    style = MaterialTheme.typography.bodyLarge,
                    // Body text at full strength: the grey it had read faint on black.
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.82f),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.widthIn(max = 420.dp),
                )
            }
        }
        item {
            Column(Modifier.padding(horizontal = 24.dp)) {
                Spacer(Modifier.height(24.dp))
                if (invite == null) {
                    ModeSwitch(joining, onPick = { joining = it }, enabled = !opening)
                    Spacer(Modifier.height(24.dp))
                }
                FieldLabel("Your name")
                NameField(name, { name = it.take(30) }, enabled = !opening)
                Spacer(Modifier.height(20.dp))
                if (invite != null) {
                    FieldLabel("Room")
                    Text(
                        invite.pretty,
                        Modifier.fillMaxWidth().roomCard(inset = 0.dp).padding(vertical = 18.dp),
                        style = MaterialTheme.typography.headlineSmall.copy(fontFamily = FontFamily.Monospace, letterSpacing = 3.sp),
                        fontWeight = FontWeight.SemiBold,
                        textAlign = TextAlign.Center,
                    )
                    Spacer(Modifier.height(16.dp))
                    Button(onClick = { join() }, enabled = canJoin, modifier = Modifier.fillMaxWidth().height(56.dp), shape = CircleShape) { Text("Join") }
                } else {
                    val still = AppSettings.ui.collectAsState().value.reduceAnimation
                    AnimatedContent(
                        joining,
                        transitionSpec = {
                            val way = if (targetState) 1 else -1
                            if (still) fadeIn(snap()) togetherWith fadeOut(snap())
                            else (fadeIn(tween(200, 60)) + slideInHorizontally(tween(240)) { it / 10 * way }) togetherWith
                                (fadeOut(tween(120)) + slideOutHorizontally(tween(200)) { -it / 12 * way })
                        },
                        label = "mode",
                    ) { join_ ->
                        if (!join_) {
                            StartButton(opening = opening, enabled = name.isNotBlank()) { onStart(name) }
                        } else Column {
                            Row(Modifier.padding(bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.weight(1f)) { FieldLabel("Room code", bottom = 0.dp) }
                                androidx.compose.material3.TextButton(onClick = paste, enabled = !opening) {
                                    Icon(ImageVector.vectorResource(AppIcons.ContentPaste), null, Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Paste")
                                }
                            }
                            CodeField(
                                typed,
                                onChange = { edit ->
                                    typed = edit.raw
                                    if (edit.rejected) { turnedAway = true; shake++ } else turnedAway = false
                                },
                                onGo = { if (canJoin) join() else if (parsed == null) { turnedAway = false; shake++ } },
                                shake = shake,
                                enabled = !opening,
                            )
                            Text(
                                when {
                                    turnedAway -> "Room codes never use 0, 1, I or O"
                                    parsed != null && name.isBlank() -> "Add your name above to join"
                                    parsed != null -> com.opentune.i18n.Tr.f("Ready to join {0}", parsed.pretty)
                                    else -> "Type the code, or paste the code or invite link"
                                },
                                Modifier.padding(start = 4.dp, top = 8.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = when {
                                    turnedAway -> MaterialTheme.colorScheme.error
                                    parsed != null -> MaterialTheme.colorScheme.primary
                                    else -> MaterialTheme.colorScheme.onSurfaceVariant
                                },
                            )
                            Spacer(Modifier.height(16.dp))
                            // Joining is this side's one action, so it's the main button here.
                            Button(onClick = { join() }, enabled = canJoin, modifier = Modifier.fillMaxWidth().height(56.dp), shape = CircleShape) {
                                Text("Join a room", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                            }
                            Text(
                                "If the host has approval on, you wait for them to let you in.",
                                Modifier.fillMaxWidth().padding(top = 10.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(36.dp))
                PrivacyNote()
                Spacer(Modifier.height(32.dp))
            }
        }
    }
}

/**
 * Start a room or join one, as two halves of one control; the lit half slides across.
 * Like a pair of tabs, it shows one task at a time instead of both stacked down the page.
 */
@Composable
private fun ModeSwitch(joining: Boolean, onPick: (Boolean) -> Unit, enabled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val still = AppSettings.ui.collectAsState().value.reduceAnimation
    val haptics = com.opentune.ui.components.rememberHaptics()
    val at by animateFloatAsState(if (joining) 1f else 0f, if (still) snap() else spring(dampingRatio = 0.85f, stiffness = 520f), label = "mode")
    androidx.compose.foundation.layout.BoxWithConstraints(
        Modifier.fillMaxWidth().height(48.dp).clip(CircleShape).background(scheme.surfaceContainerHigh).padding(4.dp),
    ) {
        val half = maxWidth / 2
        Box(
            Modifier.width(half).fillMaxHeight().graphicsLayer { translationX = at * half.toPx() }
                .clip(CircleShape).background(scheme.primary.copy(alpha = 0.18f)),
        )
        Row(Modifier.fillMaxSize()) {
            listOf(false to "Host", true to "Join").forEach { (side, label) ->
                val chosen = side == joining
                Box(
                    Modifier.weight(1f).fillMaxHeight().clip(CircleShape)
                        .clickable(enabled = enabled && !chosen, role = Role.Tab) { haptics.press(); onPick(side) }
                        .semantics { selected = chosen },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (chosen) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (chosen) scheme.primary else scheme.onSurfaceVariant,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * The group icon with rings that keep spreading out from it and fading, and
 * three friends drifting round it. Still, with reduce animation on.
 */
@Composable
private fun Hero(height: Dp = 176.dp) {
    val still = AppSettings.ui.collectAsState().value.reduceAnimation
    val scheme = MaterialTheme.colorScheme
    val time = if (still) null else rememberInfiniteTransition(label = "hero")
    val pulse = time?.animateFloat(0f, 1f, infiniteRepeatable(tween(3_600, easing = LinearEasing), RepeatMode.Restart), label = "rings")
    val turn = time?.animateFloat(0f, 360f, infiniteRepeatable(tween(24_000, easing = LinearEasing), RepeatMode.Restart), label = "orbit")
    Box(
        Modifier.fillMaxWidth().height(height).drawBehind {
            val inner = 40.dp.toPx()
            val outer = 84.dp.toPx()
            val p = pulse?.value ?: 0f
            for (i in 0 until RINGS) {
                val f = (p + i.toFloat() / RINGS) % 1f
                // Fades in from the icon, out at the edge.
                val alpha = (if (f < 0.15f) f / 0.15f else (1f - f) / 0.85f) * 0.28f
                drawCircle(scheme.primary.copy(alpha = alpha), radius = inner + (outer - inner) * f, style = Stroke(1.5.dp.toPx()))
            }
            val orbit = inner + (outer - inner) * 0.55f
            val start = turn?.value ?: 20f
            ORBIT_COLORS.forEachIndexed { i, c ->
                val a = Math.toRadians((start + i * 120.0) % 360.0)
                val at = Offset(center.x + orbit * kotlin.math.cos(a).toFloat(), center.y + orbit * kotlin.math.sin(a).toFloat())
                drawCircle(Color(c).copy(alpha = 0.9f), radius = (5 + i).dp.toPx(), center = at)
            }
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(
            Modifier.size(76.dp).background(scheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(ImageVector.vectorResource(AppIcons.Groups), null, Modifier.size(40.dp), tint = scheme.onPrimaryContainer) }
    }
}

private const val RINGS = 3
private val ORBIT_COLORS = listOf(0xFF4FC3F7, 0xFFFFD54F, 0xFFF06292)

@Composable
private fun FieldLabel(text: String, bottom: Dp = 8.dp) {
    Text(
        text,
        Modifier.padding(start = 4.dp, bottom = bottom),
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** A soft rounded field with a person icon; its edge lights up while typing. */
@Composable
private fun NameField(name: String, onChange: (String) -> Unit, enabled: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val interaction = remember { MutableInteractionSource() }
    val focused by interaction.collectIsFocusedAsState()
    val edge by animateColorAsState(if (focused) scheme.primary else scheme.outlineVariant.copy(alpha = 0.7f), label = "edge")
    val shape = AppShapes.medium
    BasicTextField(
        name, onChange,
        enabled = enabled,
        singleLine = true,
        interactionSource = interaction,
        textStyle = MaterialTheme.typography.titleMedium.copy(color = scheme.onSurface),
        cursorBrush = SolidColor(scheme.primary),
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Done),
        modifier = Modifier.fillMaxWidth().height(56.dp)
            .background(scheme.surfaceContainerHigh, shape)
            .border(if (focused) 2.dp else 1.dp, edge, shape)
            .semantics { contentDescription = "Your name" },
        decorationBox = { field ->
            Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(ImageVector.vectorResource(AppIcons.Person), null, Modifier.size(22.dp), tint = if (focused) scheme.primary else scheme.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (name.isEmpty()) Text("How friends will see you", style = MaterialTheme.typography.titleMedium, color = scheme.onSurfaceVariant.copy(alpha = 0.7f))
                    field()
                }
            }
        },
    )
}

/** Start a room: while the room opens, the button draws in and turns into a spinner. */
@Composable
private fun StartButton(opening: Boolean, enabled: Boolean, onClick: () -> Unit) {
    val still = AppSettings.ui.collectAsState().value.reduceAnimation
    val scheme = MaterialTheme.colorScheme
    val haptics = com.opentune.ui.components.rememberHaptics()
    val narrow by animateFloatAsState(
        if (opening) 1f else 0f,
        if (still) snap() else spring(dampingRatio = 0.8f, stiffness = 380f),
        label = "morph",
    )
    Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxWidth(1f - 0.28f * narrow).height(56.dp)
                .graphicsLayer { alpha = if (enabled || opening) 1f else 0.4f }
                .clip(CircleShape)
                .background(scheme.primary)
                .clickable(enabled = enabled && !opening, role = Role.Button) { haptics.press(); onClick() }
                .semantics { if (opening) stateDescription = "Opening the room" },
            contentAlignment = Alignment.Center,
        ) {
            AnimatedContent(
                opening,
                transitionSpec = { if (still) fadeIn(snap()) togetherWith fadeOut(snap()) else fadeIn(tween(180, 80)) togetherWith fadeOut(tween(120)) },
                label = "start",
            ) { busy ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (busy) CircularProgressIndicator(Modifier.size(20.dp), color = scheme.onPrimary, strokeWidth = 2.dp)
                    else Icon(ImageVector.vectorResource(AppIcons.Groups), null, Modifier.size(22.dp), tint = scheme.onPrimary)
                    Spacer(Modifier.width(10.dp))
                    Text(
                        if (busy) "Opening the room…" else "Start a room",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = scheme.onPrimary,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** What rooms are and what travels through them, a line each with its own mark, quietly under the actions. */
@Composable
private fun PrivacyNote() {
    val scheme = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text("How rooms work", style = MaterialTheme.typography.titleSmall, color = scheme.onSurface)
        listOf(
            AppIcons.Lock to "Music, chat and voice messages are encrypted.",
            AppIcons.Podcasts to "Rooms run over public Nostr relays, which only pass messages along and don't keep them.",
            AppIcons.PhoneAndroid to "Each phone plays the music itself.",
        ).forEach { (icon, line) ->
            Row(verticalAlignment = Alignment.Top) {
                Icon(ImageVector.vectorResource(icon), null, Modifier.padding(top = 1.dp).size(18.dp), tint = scheme.onSurfaceVariant)
                Spacer(Modifier.width(12.dp))
                Text(line, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            }
        }
    }
}

/**
 * The room's glass: a film of the surface, lit a little along the top, with
 * a bright hairline edge, as on the app's popups. [inset] is the gap to the
 * screen edge.
 */
@Composable
private fun Modifier.roomCard(inset: Dp = 16.dp): Modifier {
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() <= 0.5f
    val shape = AppShapes.large
    return this.fillMaxWidth().padding(horizontal = inset).clip(shape)
        .background(scheme.surfaceContainerHigh.copy(alpha = if (dark) 0.78f else 0.88f))
        .background(Brush.verticalGradient(0f to Color.White.copy(alpha = if (dark) 0.06f else 0.16f), 0.4f to Color.White.copy(alpha = 0f)))
        .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = if (dark) 0.16f else 0.5f), Color.White.copy(alpha = 0.03f))), shape)
}

/** The gap above and below each card on the room page. */
private val GAP = 6.dp

@Composable
internal fun RoomView(
    r: Together.Room,
    onBack: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    openInvite: Boolean = false,
    /** The keyboard's inset; a test hands in its own. */
    keyboard: WindowInsets = WindowInsets.ime,
) {
    val context = LocalContext.current
    val still = AppSettings.ui.collectAsState().value.reduceAnimation
    // This page IS the chat: said so, so a message arriving on it is no
    // news (see [Together.chatOnScreen] and AppRoot's pill).
    androidx.compose.runtime.DisposableEffect(r.code.raw) {
        Together.pageChat(true)
        onDispose { Together.pageChat(false) }
    }
    val density = LocalDensity.current
    val focus = LocalFocusManager.current
    var message by rememberSaveable { mutableStateOf("") }
    var inviting by rememberSaveable(r.code.raw) { mutableStateOf(openInvite) }
    var open by rememberSaveable(r.code.raw) { mutableStateOf(false) }
    var stickersOpen by rememberSaveable { mutableStateOf(false) }
    // What a message dragged out of the chat answers (see [ChatBubble]); it
    // rides above the writing box until it's sent or taken back.
    var replying by remember(r.code.raw) { mutableStateOf<Together.ChatLine?>(null) }
    // The "is writing" sign: said when it starts and when it stops, and again every few
    // seconds while it goes on, so it doesn't fade at the other end of a long thought.
    // Not too often, though: relays meter the events a key may say, and the
    // sign is the chattiest thing in the room.
    var writing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(writing) { while (writing) { delay(6_000); Together.type(true) } }
    val stoppedWriting = {
        if (writing) { writing = false; Together.type(false) }
        Unit
    }
    val typing = remember { FocusRequester() }
    val list = rememberLazyListState()
    // The island sits on the dock, and on the keyboard while it's up.
    KeepChromeOut()
    KeyboardResizes()
    val island = r.phase != Together.Phase.Ended
    // The keyboard moves every frame as it slides, and the island every frame as it opens:
    // both are read only while laying out and drawing, never here, so the room page isn't
    // composed again on each of those frames; only the island, the list's padding and the fade move.
    val page by rememberUpdatedState(contentPadding)
    val islandHeight = remember { mutableStateOf(ISLAND_HEIGHT) }
    val above: Density.() -> Dp = remember(keyboard) {
        { maxOf(page.calculateBottomPadding() - ISLAND_DROP, keyboard.getBottom(this).toDp() + 8.dp, 8.dp) }
    }
    // The queue drawer opens in its own window now (see [QueueDrawer]), over
    // everything, so the page's own bounds no longer shape it.
    val listBottom: Density.() -> Dp = remember(island, above) {
        { if (island) above() + islandHeight.value + 16.dp else page.calculateBottomPadding() }
    }
    val listPadding = remember(listBottom, density) { LazyBottomPadding { listBottom(density) } }
    // The chat's last line: the room's sections follow the chat now, so the
    // chat's end isn't the page's end. The header, the code and what's playing
    // come first; whether the hold note and the waiting requests do, each adds
    // its own lines before the chat's.
    val chatEndIndex = 3 + (if (r.holding) 1 else 0) +
        (if (r.hosting && r.requests.isNotEmpty()) 1 + r.requests.size else 0) + r.chat.size
    val chatEnd by rememberUpdatedState(chatEndIndex)
    // New messages are followed only by someone already reading the end of
    // the chat, or writing in it, so a room always opens at its top: the
    // code, the invite and what's playing.
    val atEnd by remember(chatEndIndex) {
        derivedStateOf {
            val seen = list.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            (list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0) && seen >= chatEndIndex
        }
    }
    var heard by remember(r.code) { mutableIntStateOf(r.chat.size) }
    // A finger on the list owns it: while one holds it — reading, choosing,
    // copying — nothing else moves it, not a new line and not the keyboard
    // rising. Where the finger leaves it is where it stays.
    val touching = remember { mutableStateOf(false) }
    LaunchedEffect(r.chat.size) {
        val added = r.chat.size > heard
        heard = r.chat.size
        if (added && (open || atEnd) && !touching.value) list.animateScrollToItem(chatEnd)
    }
    // Where the chat was left, by the line that was on top of it: the anchor
    // outlives any remount, so the page being made again opens where it was
    // left, not at the chat's start.
    var anchorId by rememberSaveable(r.code.raw) { mutableStateOf<String?>(null) }
    LaunchedEffect(list.isScrollInProgress) {
        if (list.isScrollInProgress) return@LaunchedEffect
        val first = list.layoutInfo.visibleItemsInfo.firstOrNull() ?: return@LaunchedEffect
        if (first.index > 0) (first.key as? String)?.takeIf { it.isNotEmpty() }?.let { anchorId = it }
    }
    LaunchedEffect(r.code.raw, r.chat.isNotEmpty()) {
        val id = anchorId ?: return@LaunchedEffect
        val before = 3 + (if (r.holding) 1 else 0) +
            (if (r.hosting && r.requests.isNotEmpty()) 1 + r.requests.size else 0)
        val at = r.chat.indexOfFirst { (it.id.ifEmpty { it.at.toString() + ":" + it.text.hashCode() }) == id }
        if (at > 0) list.scrollToItem(before + at)
    }
    // Reading the chat tells its senders: lines on screen are ticked as read
    // (see [Msg.Read]) — when the page opens, when its end is on screen, and
    // when something new arrives while it is.
    LaunchedEffect(r.code) { Together.readChatNow() }
    LaunchedEffect(atEnd) { if (atEnd) Together.readChatNow() }
    LaunchedEffect(r.chat.size) { if (open || atEnd) Together.readChatNow() }
    // Open, the newest messages stay in sight as the island and the keyboard rise.
    // Only as the keyboard RISES, and only while no finger holds the list:
    // its inset flickers on its own — the clipboard strip, suggestions, a
    // toolbar coming and going — and chasing every flicker yanked the chat
    // out from under a finger at work there.
    LaunchedEffect(open, listBottom) {
        if (open) {
            var was = listBottom(density)
            snapshotFlow { listBottom(density) }.collect { now ->
                if (now > was && !touching.value) list.scrollToItem(chatEnd)
                was = now
            }
        }
    }
    val close = { open = false; focus.clearFocus() }
    androidx.activity.compose.BackHandler(enabled = open, onBack = close)
    // The room rises into place when it opens.
    val shown = remember(r.code) { Animatable(if (still) 1f else 0f) }
    LaunchedEffect(r.code) { if (!still) shown.animateTo(1f, spring(dampingRatio = 0.9f, stiffness = 240f)) }
    if (inviting) InviteSheet(r.code, r.hosting, onDismiss = { inviting = false })
    if (stickersOpen) StickerSheet(onDismiss = { stickersOpen = false })
    val meSpeaking by Together.speaking.collectAsState()
    val speaking = r.talking.toSet() + listOfNotNull(r.myId.takeIf { meSpeaking })
    GlassPage(
        Modifier.fillMaxSize().graphicsLayer {
            alpha = shown.value.coerceIn(0f, 1f)
            translationY = (1f - shown.value) * 28.dp.toPx()
        },
        overlay = {
            if (island) {
                RoomIsland(
                    r, speaking, open,
                    onOpen = { if (it) open = true else close() },
                    message = message,
                    onMessage = { m ->
                        message = m.take(2000)
                        if (m.isNotBlank() && !writing) { writing = true; Together.type(true) }
                        else if (m.isBlank()) stoppedWriting()
                    },
                    onSend = {
                        Together.say(message, reply = replying?.let { Together.replyTo(it) })
                        replying = null; message = ""; stoppedWriting()
                    },
                    onStickers = { stickersOpen = true },
                    typing = typing,
                    still = still,
                    replying = replying,
                    onReplying = { replying = it },
                    modifier = Modifier.align(Alignment.BottomCenter).bottomPadding(above)
                        .onSizeChanged { islandHeight.value = with(density) { it.height.toDp() } },
                )
            }
        },
    ) {
        LazyColumn(
            Modifier.fillMaxSize()
                // Whether a finger is on the list, said as it comes and goes
                // (see [touching]): watched quietly, taking nothing.
                .pointerInput(Unit) {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        touching.value = true
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                if (!event.changes.any { it.pressed }) break
                            }
                        } finally {
                            touching.value = false
                        }
                    }
                }
                .pointerInput(open) {
                    // A tap on the page, off any button, folds the island away.
                    if (open) detectTapGestures { close() }
                },
            state = list,
            contentPadding = listPadding,
        ) {
            item { PageHeader(if (r.hosting) "Your room" else com.opentune.i18n.Tr.f("{0}'s room", r.hostName ?: com.opentune.i18n.Tr.t("Friend")), onBack = onBack) }
            item { CodeCard(r, onInvite = { inviting = true }, onCopy = { copyCode(context, r.code) }) }
            item { NowInRoom(r) }
            if (r.holding) {
                item {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = GAP)
                            .background(MaterialTheme.colorScheme.tertiaryContainer, AppShapes.large).padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("Paused for you. The room keeps playing.", Modifier.weight(1f), color = MaterialTheme.colorScheme.onTertiaryContainer)
                        Button(onClick = { Together.intercept(Together.Control.PlayPause) }) { Text("Catch up") }
                    }
                }
            }
            if (r.hosting && r.requests.isNotEmpty()) {
                item { SectionHeader("Asking to join", subtitle = com.opentune.i18n.Tr.f("{0} waiting", r.requests.size)) }
                items(r.requests.size, key = { "req:" + r.requests[it].id }) { i -> RequestRow(r.requests[i]) }
            }
            // The chat comes first now, right under what's playing: it's the
            // room's own conversation, and the room's sections follow it down
            // rather than sitting on top of it (see [chatEnd] for where it ends).
            item { SectionHeader("Chat") }
            if (r.chat.isEmpty()) {
                item { Text("Say hi.", Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            // What a line is, dragged sideways, is what it answers: the bubble
            // itself tells the writing box (see [ChatBubble]). Each line is
            // keyed by its own name — never its place — so an old line falling
            // off the end never moves every bubble's key under the reader.
            items(r.chat, key = { it.id.ifEmpty { it.at.toString() + ":" + it.text.hashCode() } }) { line ->
                ChatBubble(line, r) { l -> replying = l; open = true }
            }
            // What followed the chat down the page — who's listening, the
            // members, the settings — moved into the queue's drawer (see
            // [QueueDrawer]): the chat is the page, and everything else is
            // pulled out when it's wanted, out of the chat's way.
        }
        // The page fades out above the island and is still under it and the
        // dock, so they rest on something rather than hang over the chat.
        if (island) {
            val base = MaterialTheme.colorScheme.background
            val fade = 36.dp
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .layout { measurable, constraints ->
                        val height = (fade + islandHeight.value + above()).roundToPx().coerceAtLeast(0)
                        val placeable = measurable.measure(constraints.copy(minHeight = height, maxHeight = height))
                        layout(placeable.width, height) { placeable.place(0, 0) }
                    }
                    .drawBehind {
                        val solid = ((fade + islandHeight.value / 2).toPx() / size.height).coerceIn(0f, 1f)
                        drawRect(Brush.verticalGradient(0f to base.copy(alpha = 0f), solid * 0.5f to base.copy(alpha = 0.7f), solid to base, 1f to base))
                    },
            )
        }
        // The room's queue rides in its own window (see [RoomQueueButton]):
        // the chat owns the page, the queue — and the room's people and
        // settings — are pulled out when they're wanted.
        RoomQueueButton(r, speaking, Modifier.align(Alignment.CenterEnd).padding(end = 8.dp))
    }
}

/**
 * Bottom padding worked out as it's laid out, from state that changes every
 * frame (the keyboard as it slides), so only this element is measured again.
 */
private fun Modifier.bottomPadding(bottom: Density.() -> Dp): Modifier = layout { measurable, constraints ->
    val b = bottom().roundToPx().coerceAtLeast(0)
    val placeable = measurable.measure(constraints.offset(vertical = -b))
    layout(placeable.width, constraints.constrainHeight(placeable.height + b)) { placeable.place(0, 0) }
}

/** A list's bottom padding, read when the list is measured rather than when it's composed. */
private class LazyBottomPadding(private val bottom: () -> Dp) : PaddingValues {
    override fun calculateLeftPadding(layoutDirection: LayoutDirection): Dp = 0.dp
    override fun calculateTopPadding(): Dp = 0.dp
    override fun calculateRightPadding(layoutDirection: LayoutDirection): Dp = 0.dp
    override fun calculateBottomPadding(): Dp = bottom()
}

/**
 * The page's padding stops a little short of the dock; the island sits
 * closer, at the dock's own spacing, so it reads as the top of that stack.
 */
private val ISLAND_DROP = 4.dp

/** The island's height at rest: its top row and the edge round it, as tall as the dock. */
private val ISLAND_ROW = 52.dp
private val ISLAND_EDGE = 6.dp
private val ISLAND_HEIGHT = ISLAND_ROW + ISLAND_EDGE * 2
private val ISLAND_SHAPE: androidx.compose.foundation.shape.CornerBasedShape
    @androidx.compose.runtime.Composable @androidx.compose.runtime.ReadOnlyComposable get() = com.opentune.ui.theme.AppShapes.extraLarge

/**
 * While the room is shown, the keyboard doesn't push the whole window up:
 * the island rides up on it instead (see [RoomView]).
 */
@Composable
private fun KeyboardResizes() {
    val window = androidx.activity.compose.LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        val was = window.attributes.softInputMode
        @Suppress("DEPRECATION")
        val resize = android.view.WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        window.setSoftInputMode((was and android.view.WindowManager.LayoutParams.SOFT_INPUT_MASK_ADJUST.inv()) or resize)
        onDispose { window.setSoftInputMode(was) }
    }
}

/**
 * The room's island: one glass capsule on the dock that shows the room at
 * a glance (who's in, who's talking, the call) with Talk and the call to
 * hand. Tapped, it opens out on a spring into the message box and whether
 * you hear talk; tapping its top again, Back, or a tap on the page folds it.
 */
@Composable
private fun RoomIsland(
    r: Together.Room,
    speaking: Set<String>,
    open: Boolean,
    onOpen: (Boolean) -> Unit,
    message: String,
    onMessage: (String) -> Unit,
    onSend: () -> Unit,
    onStickers: () -> Unit,
    typing: FocusRequester,
    still: Boolean,
    /** The line being answered, dragged out of the chat (see [ChatBubble]); null for a plain message. */
    replying: Together.ChatLine? = null,
    onReplying: (Together.ChatLine?) -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val live = r.phase == Together.Phase.Live
    val inCall by Together.inCall.collectAsState()
    val recording by Together.recording.collectAsState()
    // Its edge takes the colour of what's going on: red while you record, green while anyone talks.
    val edge by animateColorAsState(
        when {
            recording != null -> scheme.error
            speaking.isNotEmpty() -> SPEAKING
            else -> Color.Transparent
        },
        if (still) snap() else tween(240),
        label = "edge",
    )
    // Opened by a tap, it's to write: the box takes the keyboard once it's there.
    var wantsKeyboard by remember { mutableStateOf(false) }
    LaunchedEffect(open, wantsKeyboard) {
        if (open && wantsKeyboard) {
            androidx.compose.runtime.withFrameNanos { }
            runCatching { typing.requestFocus() }
            wantsKeyboard = false
        }
    }
    val turn by animateFloatAsState(if (open) 1f else 0f, if (still) snap() else spring(dampingRatio = 0.8f, stiffness = 420f), label = "turn")
    Column(
        modifier.fillMaxWidth().padding(horizontal = 12.dp)
            .glass(ISLAND_SHAPE)
            .border(1.5.dp, edge, ISLAND_SHAPE)
            .padding(ISLAND_EDGE),
    ) {
        Row(Modifier.fillMaxWidth().height(ISLAND_ROW), verticalAlignment = Alignment.CenterVertically) {
            val (title, line) = islandText(r, speaking, open, message)
            Row(
                Modifier.weight(1f).height(ISLAND_ROW).clip(CircleShape)
                    .clickable(onClickLabel = if (open) "Close" else "Open the chat") {
                        if (!open) wantsKeyboard = true
                        onOpen(!open)
                    }
                    .padding(start = 4.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Faces(r.members, speaking)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            title, Modifier.weight(1f, fill = false),
                            style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                        Icon(
                            ImageVector.vectorResource(AppIcons.KeyboardArrowUp), null,
                            Modifier.size(18.dp).graphicsLayer { rotationZ = 180f * turn },
                            tint = scheme.onSurfaceVariant,
                        )
                    }
                    AnimatedContent(
                        line,
                        transitionSpec = { if (still) fadeIn(snap()) togetherWith fadeOut(snap()) else fadeIn(tween(200, 60)) togetherWith fadeOut(tween(120)) },
                        label = "line",
                    ) {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            if (live) TalkButtons(inCall)
        }
        AnimatedVisibility(
            open,
            enter = if (still) EnterTransition.None else expandVertically(spring(dampingRatio = 0.82f, stiffness = 380f)) + fadeIn(tween(220, 60)),
            exit = if (still) ExitTransition.None else shrinkVertically(spring(dampingRatio = 1f, stiffness = 500f)) + fadeOut(tween(120)),
        ) {
            Column {
                if (live) HearTalk(inCall)
                Spacer(Modifier.height(if (live) 2.dp else ISLAND_EDGE))
                // What a drag out of the chat is answering: its author and a
                // breath of it, until it's sent or taken back.
                replying?.let { quoted ->
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 4.dp)
                            .clip(AppShapes.small)
                            .background(scheme.surfaceContainerHighest, AppShapes.small)
                            .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(Modifier.width(3.dp).height(34.dp).clip(CircleShape).background(avatarColor(quoted.name)))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(quoted.name, style = MaterialTheme.typography.labelMedium, color = avatarColor(quoted.name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(
                                quoted.preview(), style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { onReplying(null) }, Modifier.size(34.dp)) {
                            Icon(ImageVector.vectorResource(AppIcons.Close), "Stop replying", Modifier.size(16.dp), tint = scheme.onSurfaceVariant)
                        }
                    }
                }
                MessageBox(message, onMessage, onSend, typing, voiceNotes = live, onStickers = onStickers)
                // Who's writing, right under the box they're writing in. The last sign is
                // held while it fades out: a leaving AnimatedVisibility composes its content
                // once more with the state already empty, and reading the writers then would
                // read an empty list — so the empty case says nothing, and the fading text
                // is the one from before, not a blank.
                val writers = r.members.filter { it.id in r.typing && it.id != r.myId }.map { it.name }
                val writing = when (writers.size) {
                    0 -> null
                    1 -> com.opentune.i18n.Tr.f("{0} is writing…", writers[0])
                    2 -> com.opentune.i18n.Tr.f("{0} and {1} are writing…", writers[0], writers[1])
                    else -> com.opentune.i18n.Tr.f("{0} and {1} more are writing…", writers[0], writers.size - 1)
                }
                var heldWriting by remember { mutableStateOf("") }
                if (writing != null) heldWriting = writing
                AnimatedVisibility(writing != null) {
                    Text(
                        heldWriting,
                        Modifier.padding(start = 10.dp, bottom = 6.dp),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}

/** What the island says in its top row: the headline and a line under it. */
@Composable
private fun islandText(r: Together.Room, speaking: Set<String>, open: Boolean, message: String): Pair<String, String> {
    val inCall by Together.inCall.collectAsState()
    val callMuted by Together.callMuted.collectAsState()
    val meSpeaking by Together.speaking.collectAsState()
    val recording by Together.recording.collectAsState()
    val talkMuted by Together.talkMuted.collectAsState()
    val talkers = r.members.filter { it.id in speaking && it.id != r.myId }.map { it.name }
    val talking = when (talkers.size) {
        0 -> null
        1 -> com.opentune.i18n.Tr.f("{0} is talking", talkers[0])
        2 -> com.opentune.i18n.Tr.f("{0} and {1} are talking", talkers[0], talkers[1])
        else -> com.opentune.i18n.Tr.f("{0} and {1} more are talking", talkers[0], talkers.size - 1)
    }
    val others = r.members.size - 1
    val writers = r.members.filter { it.id in r.typing && it.id != r.myId }.map { it.name }
    val writing = when (writers.size) {
        0 -> null
        1 -> com.opentune.i18n.Tr.f("{0} is writing…", writers[0])
        else -> com.opentune.i18n.Tr.f("{0} and {1} more are writing…", writers[0], writers.size - 1)
    }
    val rest = when {
        message.isNotBlank() && !open -> com.opentune.i18n.Tr.f("Draft: {0}", message)
        open -> if (r.phase == Together.Phase.Live) "Hold the mic to talk, or call" else "Write to the room"
        others <= 0 && r.hosting && r.phase == Together.Phase.Live -> "Share the code to bring friends in"
        else -> "Tap to chat"
    }
    return when {
        r.phase == Together.Phase.Connecting -> "Connecting…" to rest
        r.phase == Together.Phase.FindingHost -> "Looking for the host…" to rest
        r.phase == Together.Phase.Waiting -> "Waiting to be let in…" to com.opentune.i18n.Tr.f("{0} has to say yes", r.hostName ?: com.opentune.i18n.Tr.t("The host"))
        r.phase == Together.Phase.LostHost -> "Lost touch with the host" to "Still trying…"
        recording == true -> "You're talking" to "Let go to stop"
        recording == false -> "Recording a voice note" to "Let go to send it"
        inCall -> (talking ?: "In the call") to when {
            callMuted -> "You're muted"
            meSpeaking -> "You're on"
            else -> "Just talk"
        }
        talking != null -> talking to if (talkMuted) "Talk is off for you" else rest
        writing != null -> writing to if (talkMuted) "Talk is off for you" else rest
        others <= 0 -> "Just you here" to rest
        else -> com.opentune.i18n.Tr.f("{0} listening", r.members.size) to rest
    }
}

/** Up to three faces, the people talking first, then how many more. */
@Composable
private fun Faces(members: List<Member>, speaking: Set<String>) {
    val scheme = MaterialTheme.colorScheme
    val shown = members.sortedByDescending { it.id in speaking }.take(FACES)
    val more = members.size - shown.size
    // Overlapping, each cut out of the one under it by a ring of the island's colour.
    Row(horizontalArrangement = Arrangement.spacedBy((-10).dp), verticalAlignment = Alignment.CenterVertically) {
        shown.forEachIndexed { i, m ->
            Box(
                Modifier.zIndex((FACES - i).toFloat()).size(34.dp).background(scheme.surfaceContainerHigh, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Avatar(m.name, 30.dp, speaking = m.id in speaking) }
        }
        if (more > 0) {
            Box(
                Modifier.size(34.dp).background(scheme.surfaceContainerHigh, CircleShape).padding(2.dp)
                    .background(scheme.surfaceContainerHighest, CircleShape),
                contentAlignment = Alignment.Center,
            ) { Text("+$more", style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant, maxLines = 1) }
        }
    }
}

private const val FACES = 3

/**
 * Talk and the call, round and as tall as the island's row: call and hold
 * the mic to talk, or, in the call, mute and hang up.
 */
@Composable
private fun TalkButtons(inCall: Boolean) {
    val context = LocalContext.current
    val callMuted by Together.callMuted.collectAsState()
    val recording by Together.recording.collectAsState()
    val haptics = com.opentune.ui.components.rememberHaptics()
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
        if (granted && Together.startCall()) haptics.press()
    }
    val scheme = MaterialTheme.colorScheme
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        if (inCall) {
            FilledTonalIconButton(
                onClick = { haptics.tick(); Together.setCallMuted(!callMuted) },
                modifier = Modifier.size(ISLAND_ROW),
                colors = if (callMuted) IconButtonDefaults.filledTonalIconButtonColors(containerColor = scheme.errorContainer, contentColor = scheme.onErrorContainer)
                    else IconButtonDefaults.filledTonalIconButtonColors(containerColor = scheme.surfaceContainerHighest),
            ) {
                Icon(if (callMuted) ImageVector.vectorResource(AppIcons.MicOff) else ImageVector.vectorResource(AppIcons.Mic), if (callMuted) "Unmute" else "Mute")
            }
            FilledIconButton(
                onClick = { haptics.tick(); Together.endCall() },
                modifier = Modifier.size(ISLAND_ROW),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = scheme.error, contentColor = scheme.onError),
            ) { Icon(ImageVector.vectorResource(AppIcons.CallEnd), "Leave the call") }
        } else {
            FilledTonalIconButton(
                onClick = {
                    val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) ==
                        android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (!granted) ask.launch(android.Manifest.permission.RECORD_AUDIO)
                    else if (Together.startCall()) haptics.press()
                },
                modifier = Modifier.size(ISLAND_ROW),
                colors = IconButtonDefaults.filledTonalIconButtonColors(containerColor = scheme.surfaceContainerHighest),
            ) { Icon(ImageVector.vectorResource(AppIcons.Call), "Join the call") }
            val talking = recording == true
            val fill by animateColorAsState(if (talking) scheme.error else scheme.primary, label = "talk")
            HoldToRecord(
                live = true,
                Modifier.size(ISLAND_ROW).background(fill, CircleShape).semantics { contentDescription = "Hold to talk" },
            ) { held ->
                Icon(ImageVector.vectorResource(AppIcons.Mic), null, Modifier.size(24.dp), tint = if (held) scheme.onError else scheme.onPrimary)
            }
        }
    }
}

/** Whether you hear talk, as a chip, with the one thing worth knowing about it. */
@Composable
private fun HearTalk(inCall: Boolean) {
    val scheme = MaterialTheme.colorScheme
    val muted by Together.talkMuted.collectAsState()
    val haptics = com.opentune.ui.components.rememberHaptics()
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.clip(CircleShape)
                .background(if (muted) scheme.surfaceContainerHighest else scheme.secondaryContainer)
                .toggleable(!muted, role = Role.Switch) { haptics.tick(); Together.setTalkMuted(!it) }
                .padding(start = 10.dp, end = 14.dp, top = 7.dp, bottom = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val ink = if (muted) scheme.onSurfaceVariant else scheme.onSecondaryContainer
            Icon(if (muted) ImageVector.vectorResource(AppIcons.VolumeOff) else ImageVector.vectorResource(AppIcons.VolumeUp), null, Modifier.size(18.dp), tint = ink)
            Spacer(Modifier.width(6.dp))
            Text("Hear talk", style = MaterialTheme.typography.labelLarge, color = ink)
        }
        Spacer(Modifier.width(8.dp))
        // The room's voices, as loud as wanted here: some phones have no call-volume
        // slider to offer while a room runs, so the room has its own.
        var volumesOpen by remember { mutableStateOf(false) }
        IconButton(onClick = { volumesOpen = true }, Modifier.size(32.dp)) {
            Icon(ImageVector.vectorResource(AppIcons.Tune), "Voice volumes", Modifier.size(18.dp), tint = scheme.onSurfaceVariant)
        }
        if (volumesOpen) VoiceVolumes { volumesOpen = false }
        Spacer(Modifier.width(4.dp))
        Text(
            if (inCall) "Headphones keep the room from echoing" else "Nothing is saved",
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = scheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** The room's own voice volumes: what you hear, and how loud your own voice goes out. */
@Composable
private fun VoiceVolumes(onDismiss: () -> Unit) {
    val talk by Together.talkVolume.collectAsState()
    val mic by Together.micGain.collectAsState()
    com.opentune.ui.components.FloatingDialog(
        onDismissRequest = onDismiss,
        title = { Text("Voice volumes") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Voices you hear", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    talk, { Together.setTalkVolume(it) },
                    valueRange = 0f..3f,
                )
                Text(
                    com.opentune.i18n.Tr.f("{0}% — past 100 they play louder than the phone's call volume", (talk * 100).toInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(8.dp))
                Text("Your microphone", style = MaterialTheme.typography.bodyMedium)
                Slider(
                    mic, { Together.setMicGain(it) },
                    valueRange = 0.5f..3f,
                )
                Text(
                    com.opentune.i18n.Tr.f("{0}% — how loud the others hear you", (mic * 100).toInt()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        confirmButton = { com.opentune.ui.components.SheetButton("Close", onClick = onDismiss, closes = true) },
    )
}

/** The message box, with send once there's something to send, or the voice note mic. */
/**
 * One image on its way to the room, from wherever it came — the pack, a
 * keyboard, a search. What fits a message (see [Stickers.prepared]) goes
 * inside it, sealed, the way a sticker should; one too heavy to move inside
 * it goes by link (see [GifLinks.upload]) whole and moving, the way the GIFs
 * tab sends its own. Relays throw away oversized messages whole — the
 * friend's screen shows an empty bubble — so the "too heavy" line is what
 * keeps a message a message. Only when no host will take it does what fits
 * go instead. Done off the main thread: a heavy GIF shouldn't stall the
 * field it was sent from.
 */
private fun sendImageToChat(
    raw: ByteArray,
    context: android.content.Context,
    scope: kotlinx.coroutines.CoroutineScope,
) {
    scope.launch {
        val keep = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) { Stickers.prepared(raw) }
        val moving = Stickers.animated(raw)
        when {
            // A still picture that wouldn't prepare is no picture at all.
            keep == null && !moving -> com.opentune.data.Pills.info("Couldn't add that image", context)
            // A moving one that lost its motion in the preparing — or wouldn't
            // prepare at all — goes by link, whole and moving.
            moving && (keep == null || !Stickers.animated(keep)) -> {
                // A heavy one takes a moment to host: said out loud, so the
                // send doesn't look lost and go out twice.
                com.opentune.data.Pills.info("Uploading it…", context)
                val url = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    GifLinks.upload(raw, if (raw.size > 6 && String(raw, 0, 6, Charsets.US_ASCII) == "GIF89a") "gif" else "webp")
                }
                if (url != null) {
                    Together.say("", gif = url)
                    com.opentune.data.Pills.info("Sent it moving, by link", context)
                } else if (keep != null) {
                    Together.say("", sticker = java.util.Base64.getEncoder().encodeToString(keep))
                    com.opentune.data.Pills.info("Couldn't host it: sent it still", context)
                } else {
                    com.opentune.data.Pills.info("Couldn't add that image", context)
                }
            }
            else -> Together.say("", sticker = java.util.Base64.getEncoder().encodeToString(keep!!))
        }
    }
}

@Composable
private fun MessageBox(message: String, onChange: (String) -> Unit, onSend: () -> Unit, typing: FocusRequester, voiceNotes: Boolean, onStickers: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val recording by Together.recording.collectAsState()
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    // A keyboard's sticker or GIF, or one from this phone's pack: one way
    // for all of them — see [sendImageToChat].
    fun sendImage(raw: ByteArray) = sendImageToChat(raw, context, scope)
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        // Stickers and GIFs, from the phone's own pack.
        IconButton(onClick = onStickers, Modifier.size(ISLAND_ROW)) {
            Icon(ImageVector.vectorResource(AppIcons.Image), "Stickers", tint = scheme.onSurfaceVariant)
        }
        KeyboardField(
            message, onChange, onSend, ::sendImage, typing,
            Modifier.weight(1f).height(ISLAND_ROW).background(scheme.surfaceContainerHighest, CircleShape),
        )
        if (message.isNotBlank()) {
            FilledIconButton(onClick = onSend, Modifier.size(ISLAND_ROW)) { Icon(ImageVector.vectorResource(AppIcons.Send), "Send") }
        } else if (voiceNotes) {
            val note = recording == false
            HoldToRecord(
                live = false,
                Modifier.size(ISLAND_ROW).background(if (note) scheme.error else scheme.surfaceContainerHighest, CircleShape),
            ) { held ->
                Icon(ImageVector.vectorResource(AppIcons.GraphicEq),"Hold to record a voice note", Modifier.size(24.dp), tint = if (held) scheme.onError else scheme.onSurfaceVariant)
            }
        }
    }
}

/** What the field calls through, kept apart from it so the view is made once and always calls home fresh. */
private class FieldCalls {
    var onChange: (String) -> Unit = {}
    var send: () -> Unit = {}
    var image: (ByteArray) -> Unit = {}
}

/**
 * The chat's own field. It takes what the keyboard offers as well as what's
 * typed: Gboard's stickers and GIFs arrive as images through the input
 * connection (see [ImageEditText]) and are sent like any sticker, so the
 * keyboard stops saying this app doesn't take them. Focus from outside —
 * the island opening the keyboard — passes through to the field itself.
 */
@Composable
private fun KeyboardField(
    message: String,
    onChange: (String) -> Unit,
    onSend: () -> Unit,
    onImage: (ByteArray) -> Unit,
    typing: FocusRequester,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val calls = remember { FieldCalls() }
    calls.onChange = onChange
    calls.send = onSend
    calls.image = onImage
    var edit by remember { mutableStateOf<ImageEditText?>(null) }
    // What's sent leaves the field with the message's own state (see the send
    // button's clearing), so the field follows it back: cleared here, cleared there.
    androidx.compose.runtime.LaunchedEffect(message) {
        edit?.let { if (it.text.toString() != message) it.setText(message) }
    }
    Box(
        modifier
            .semantics { contentDescription = "Message the room" }
            .focusRequester(typing)
            .onFocusChanged { if (it.isFocused) edit?.requestFocus() }
            .focusable(),
    ) {
        androidx.compose.ui.viewinterop.AndroidView(
            factory = { ctx -> ImageEditText(ctx, calls) { scheme.onSurfaceVariant.toArgb() }.also { edit = it } },
            update = { it.setTextColor(scheme.onSurface.toArgb()) },
            modifier = Modifier.matchParentSize(),
        )
        // The hint, as with the other fields: under the field's own text, gone once there is any.
        if (message.isEmpty()) {
            Text(
                "Message the room",
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.align(Alignment.CenterStart).padding(horizontal = 18.dp),
            )
        }
    }
}

/**
 * An [android.widget.EditText] that also takes the keyboard's images: what a
 * keyboard hands over through the input connection's commitContent channel,
 * which is how its stickers and GIFs are offered (and refused, when a field
 * doesn't say it accepts them). Arriving images go to [calls].
 */
private class ImageEditText(
    context: android.content.Context,
    private val calls: FieldCalls,
    hintColor: () -> Int = { 0 },
) : android.widget.EditText(context) {

    init {
        background = null
        setPadding(0, 0, 0, 0)
        isSingleLine = true
        gravity = android.view.Gravity.CENTER_VERTICAL
        imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_SEND
        inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
        setHintTextColor(hintColor())
        textSize = 16f
        addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: android.text.Editable?) { calls.onChange(s?.toString() ?: "") }
        })
        setOnEditorActionListener { _, actionId, keyEvent ->
            val pressed = actionId == android.view.inputmethod.EditorInfo.IME_ACTION_SEND ||
                (keyEvent?.action == android.view.KeyEvent.ACTION_DOWN && keyEvent.keyCode == android.view.KeyEvent.KEYCODE_ENTER)
            if (pressed) { calls.send(); true } else false
        }
        // The newer keyboards' way of handing images over (and the system's, for what's
        // pasted or dragged in): the view itself is asked, not the input connection.
        androidx.core.view.ViewCompat.setOnReceiveContentListener(this, IMAGE_TYPES) { _, payload ->
            val offered = payload.clip
            var took = false
            for (i in 0 until offered.itemCount) {
                val item = offered.getItemAt(i)
                if (item.uri != null && take(item.uri)) took = true
            }
            if (took) {
                // An image was taken, and with it the whole offer: a keyboard's
                // leftover text is the picture's own link, which would otherwise sit
                // typed in the field as a second message waiting to happen.
                null
            } else {
                payload
            }
        }
    }

    override fun onCreateInputConnection(outAttrs: android.view.inputmethod.EditorInfo): android.view.inputmethod.InputConnection? {
        val ic = super.onCreateInputConnection(outAttrs)
        androidx.core.view.inputmethod.EditorInfoCompat.setContentMimeTypes(outAttrs, IMAGE_TYPES)
        if (ic == null) return null
        return androidx.core.view.inputmethod.InputConnectionCompat.createWrapper(ic, outAttrs) { input, flags, _ ->
            // Some keyboards hand the image over without the read already granted;
            // asking for it is what lets the read through. True is what tells the
            // keyboard it was taken, and keeps it offering.
            if (flags and androidx.core.view.inputmethod.InputConnectionCompat.INPUT_CONTENT_GRANT_READ_URI_PERMISSION == 0) {
                runCatching { input.requestPermission() }
            }
            take(input.contentUri)
        }
    }

    /** Reads the image at [uri] from whoever offered it; null when it can't be read. */
    private fun read(uri: android.net.Uri): ByteArray? =
        runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()

    /**
     * An offered image, read and handed to the room; true when taken. The
     * same image arriving twice (some keyboards offer it through both of the
     * channels above) is taken once — a repeat within a few seconds isn't a
     * second message, and one whose read fails right after a good take is
     * the duplicate (its grant doesn't reach this channel): quietly nothing.
     * A read that fails on its own says NOT taken — telling the keyboard
     * otherwise would swallow the image when it was about to hand it over
     * again, through the other channel that does work.
     */
    private fun take(uri: android.net.Uri?): Boolean {
        if (uri == null) return false
        val now = System.currentTimeMillis()
        if (tookAt?.first == uri.toString() && now - (tookAt?.second ?: 0) < 3_000) return true
        val bytes = read(uri)
        if (bytes != null && bytes.isNotEmpty()) {
            tookAt = uri.toString() to now
            calls.image(bytes)
            return true
        }
        if (tookAt != null && now - (tookAt?.second ?: 0) < 8_000) return true
        // A quiet retry, for when the grant was only slow to land. The
        // keyboard's other channel may hand the same image over meanwhile:
        // one image, one message — the retry keeps quiet for a repeat of
        // what just went out.
        val triedAt = now
        Thread {
            Thread.sleep(300)
            val again = read(uri)
            if (again != null && again.isNotEmpty() && (tookAt == null || triedAt - (tookAt?.second ?: 0) >= 8_000)) {
                tookAt = uri.toString() to System.currentTimeMillis()
                calls.image(again)
            } else if (again == null || again.isEmpty()) {
                com.opentune.data.together.JamLog.event("keyboard", "read failed for ${uri.scheme ?: "?"} offer")
            }
        }.start()
        return false
    }

    /** The last image taken, and when: see [take]. */
    private var tookAt: Pair<String, Long>? = null

    private companion object {
        val IMAGE_TYPES = arrayOf("image/gif", "image/webp", "image/png", "image/jpeg")
    }
}

/** The code, how the room is doing, the ways to bring people in, and the way out. */
@Composable
private fun CodeCard(r: Together.Room, onInvite: () -> Unit, onCopy: () -> Unit) {
    Column(
        Modifier.padding(vertical = GAP).roomCard().padding(start = 20.dp, end = 20.dp, top = 22.dp, bottom = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("ROOM CODE", style = MaterialTheme.typography.labelMedium, letterSpacing = 2.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(6.dp))
        Text(r.code.pretty, fontSize = 32.sp, fontWeight = FontWeight.Bold, fontFamily = FontFamily.Monospace, letterSpacing = 2.sp, maxLines = 1)
        Spacer(Modifier.height(10.dp))
        LiveStatus(r)
        if (r.phase != Together.Phase.Ended) {
            Spacer(Modifier.height(18.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Button(onClick = onInvite, Modifier.weight(1f).height(48.dp)) {
                    Icon(ImageVector.vectorResource(AppIcons.PersonAdd), null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Invite")
                }
                FilledTonalButton(onClick = onCopy, Modifier.weight(1f).height(48.dp)) {
                    Icon(ImageVector.vectorResource(AppIcons.ContentCopy), null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Copy code")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        // Right beside Invite now, so ending everyone's room asks first; leaving or closing doesn't.
        var confirmEnd by remember { mutableStateOf(false) }
        if (confirmEnd) {
            com.opentune.ui.components.FloatingDialog(
                onDismissRequest = { confirmEnd = false },
                title = { Text("End the room?") },
                text = { Text("Everyone in it stops listening together.") },
                confirmButton = {
                    com.opentune.ui.components.SheetButton("End room", tone = com.opentune.ui.components.SheetTone.Danger, onClick = { confirmEnd = false; Together.leave() })
                },
                dismissButton = { com.opentune.ui.components.SheetButton("Keep it", onClick = { confirmEnd = false }, closes = true) },
            )
        }
        TextButton(
            onClick = { if (r.hosting && r.phase != Together.Phase.Ended) confirmEnd = true else Together.leave() },
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
        ) {
            Icon(ImageVector.vectorResource(AppIcons.Logout), null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp))
            Text(
                when {
                    r.phase == Together.Phase.Ended -> "Close"
                    r.hosting -> "End room"
                    else -> "Leave room"
                },
            )
        }
    }
}

/**
 * Where the room stands, as a pill: a spinner while it connects or looks
 * for the host, a softly beating green dot once it's live, and how many
 * relays carry it.
 */
@Composable
private fun LiveStatus(r: Together.Room) {
    val still = AppSettings.ui.collectAsState().value.reduceAnimation
    val scheme = MaterialTheme.colorScheme
    val (text, busy) = when (r.phase) {
        Together.Phase.Connecting -> "Connecting…" to true
        Together.Phase.FindingHost -> "Looking for the host…" to true
        Together.Phase.Waiting -> com.opentune.i18n.Tr.f("Waiting for {0} to let you in…", r.hostName ?: com.opentune.i18n.Tr.t("the host")) to true
        Together.Phase.Live -> (if (r.hosting) com.opentune.i18n.Tr.f("Live · {0} joined", r.members.size - 1) else com.opentune.i18n.Tr.f("In step with {0}", r.hostName ?: com.opentune.i18n.Tr.t("the host"))) to false
        Together.Phase.LostHost -> "Lost touch with the host. Still trying…" to true
        Together.Phase.Ended -> (r.endedReason ?: "The room has ended") to false
    }
    val live = r.phase == Together.Phase.Live
    val tone = when {
        live -> LIVE
        r.phase == Together.Phase.LostHost -> scheme.error
        else -> scheme.onSurfaceVariant
    }
    val beat = if (live && !still) rememberInfiniteTransition(label = "live") else null
    val glow = beat?.animateFloat(0f, 1f, infiniteRepeatable(tween(1_600, easing = LinearEasing), RepeatMode.Restart), label = "beat")
    Row(
        Modifier.background(tone.copy(alpha = 0.12f), CircleShape).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (busy) CircularProgressIndicator(Modifier.size(12.dp), color = tone, strokeWidth = 1.5.dp)
        else {
            Box(
                Modifier.size(8.dp).drawBehind {
                    val g = glow?.value ?: return@drawBehind
                    drawCircle(tone.copy(alpha = (1f - g) * 0.5f), radius = size.minDimension / 2 * (1f + g * 1.4f))
                }.background(if (live) tone else scheme.outline, CircleShape),
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text + if (r.relays > 0 && r.phase != Together.Phase.Ended) com.opentune.i18n.Tr.f(" · {0} relays", r.relays) else "",
            style = MaterialTheme.typography.labelLarge,
            color = if (live) tone else scheme.onSurfaceVariant,
            maxLines = 2,
            textAlign = TextAlign.Center,
        )
    }
}

private val LIVE = Color(0xFF4CAF50)

@Composable
private fun NowInRoom(r: Together.Room) {
    val t = r.track
    Column(Modifier.padding(vertical = GAP).roomCard().padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Artwork(t?.thumb, Modifier.size(56.dp), AppShapes.medium)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("Playing in the room", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(
                    when {
                        t != null -> t.title
                        r.hostPrivate -> "A song only on the host's phone"
                        else -> "Nothing yet"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (t != null) Text(t.artist, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        AnimatedVisibility(r.hosting && t == null && !r.hostPrivate) {
            Text(
                "Play anything and the room will hear it.",
                Modifier.padding(top = 10.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (!r.hosting) {
            Text(
                "Add songs from any song's menu with Add to queue: they go to the room.",
                Modifier.padding(top = 10.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/**
 * The room's queue, tucked away: a horizontal pill at the middle of the
 * right edge, where the chat's field and its keyboard never sit, with
 * what's waiting inside it. Tapping it pulls the queue out in a window of
 * its own (see [QueuePanel]) — over the chat, the playback panel, the
 * dock, over every screen the app might be showing.
 */
@Composable
fun RoomQueueButton(r: Together.Room, speaking: Set<String> = emptySet(), modifier: Modifier = Modifier) {
    var open by rememberSaveable(r.code.raw) { mutableStateOf(false) }
    if (open) QueuePanel(r, speaking) { open = false }
    Row(
        modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape)
            .clickable { open = true }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(ImageVector.vectorResource(AppIcons.QueueMusic), null, Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(6.dp))
        Text("${r.queue.size}", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(4.dp))
        Icon(ImageVector.vectorResource(AppIcons.KeyboardArrowLeft), "Open the queue", Modifier.size(14.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/**
 * The room's drawer, in a window of its own: over the chat, over the
 * playback panel, over the dock — the queue, the people, the settings, and
 * — from anywhere but the room's own page, where the chat already is — the
 * chat itself, one panel pulled from any screen while the jam is on.
 * Tapping away from it closes it; Back steps from the chat back to the
 * queue, and out of the panel altogether.
 */
@Composable
fun QueuePanel(r: Together.Room, speaking: Set<String> = emptySet(), onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        val scheme = MaterialTheme.colorScheme
        // The panel's own two sides: the queue, and the chat for whoever is
        // somewhere else in the app with the jam on. Which side is showing
        // says whether a message arriving is news (see [Together.chatOnScreen]).
        var chatOpen by rememberSaveable(r.code.raw) { mutableStateOf(false) }
        androidx.activity.compose.BackHandler(chatOpen) { chatOpen = false }
        androidx.compose.runtime.LaunchedEffect(chatOpen) { Together.panelChat(chatOpen) }
        androidx.compose.runtime.DisposableEffect(r.code.raw) { onDispose { Together.panelChat(false) } }
        // The empty part of the screen, tapped, closes the drawer; the panel
        // itself takes its own taps quietly. The panel lays itself out over
        // the keyboard as well (see [DialogProperties]): its writing box and
        // its buttons stay in reach while one types, and the sticker sheet
        // opens above everything, the keyboard gone.
        val quiet = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
        val focus = LocalFocusManager.current
        Box(Modifier.fillMaxSize().systemBarsPadding().imePadding().clickable { onDismiss() }) {
            Box(
                Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
                    .fillMaxWidth(0.88f)
                    .background(scheme.surfaceContainerHigh, RoundedCornerShape(topStart = 24.dp, bottomStart = 24.dp))
                    .clickable(interactionSource = quiet, indication = null) {},
            ) {
                Column(Modifier.fillMaxSize().padding(vertical = 8.dp)) {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            ImageVector.vectorResource(if (chatOpen) AppIcons.Chat else AppIcons.QueueMusic), null,
                            Modifier.size(20.dp), tint = scheme.primary,
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            if (chatOpen) "Chat" else "Room queue", Modifier.weight(1f),
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        )
                        if (!chatOpen) Text(com.opentune.i18n.Tr.f("{0} songs", r.queue.size), style = MaterialTheme.typography.labelMedium, color = scheme.onSurfaceVariant)
                        Spacer(Modifier.width(8.dp))
                        IconButton(onClick = onDismiss, Modifier.size(36.dp)) {
                            Icon(ImageVector.vectorResource(AppIcons.KeyboardArrowRight), "Close", tint = scheme.onSurfaceVariant)
                        }
                    }
                    // What the room is hearing right now, said plainly: which
                    // song, who put it there, and where in it the room is.
                    NowPlayingHeader(r)
                    // The queue with the room's people and settings — or the
                    // chat itself, a whole one: the people, the call and the
                    // settings above the writing box, the way a message app
                    // lays a chat out.
                    if (chatOpen) {
                        // What the panel's chat is answering, and its stickers,
                        // kept here so the composer below can see them. The
                        // keyboard goes with the sheet's opening: the sheet
                        // takes the screen whole, the way a message app swaps
                        // the keyboard for its sticker panel.
                        var replying by remember(r.code.raw) { mutableStateOf<Together.ChatLine?>(null) }
                        var stickersOpen by rememberSaveable { mutableStateOf(false) }
                        if (stickersOpen) StickerSheet(onDismiss = { stickersOpen = false })
                        ChatInPanel(
                            r, replying,
                            onReplying = { replying = it },
                            onSettings = { chatOpen = false },
                            modifier = Modifier.weight(1f),
                        )
                        PanelComposer(
                            r, replying, { replying = null },
                            onStickers = { focus.clearFocus(); stickersOpen = true },
                        )
                    } else {
                        // The queue's own side, in one scroll — a scroll that
                        // steps aside while a song is carried by its handle
                        // (see [QueueInPanel]): the carry never becomes a
                        // scroll, and the scroll never steals a carry.
                        val scroll = rememberScrollState()
                        var carrying by remember { mutableStateOf(false) }
                        var viewTop by remember { mutableFloatStateOf(0f) }
                        var viewBottom by remember { mutableFloatStateOf(0f) }
                        Column(
                            Modifier
                                .weight(1f)
                                .onGloballyPositioned {
                                    viewTop = it.boundsInRoot().top
                                    viewBottom = it.boundsInRoot().bottom
                                }
                                .verticalScroll(scroll, enabled = !carrying),
                        ) {
                            if (r.queue.isEmpty()) {
                                Text(
                                    "Nothing coming up. Songs added from any song's menu land here.",
                                    Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = scheme.onSurfaceVariant,
                                )
                            } else {
                                QueueInPanel(r, scroll, { viewTop to viewBottom }) { carrying = it }
                            }
                            SectionHeader("Listening", subtitle = com.opentune.i18n.Tr.f("{0} in the room", r.members.size))
                            Members(r.members, r.myId, canRemove = r.hosting, speaking = speaking)
                            // The call, here too: the chat's own tab carries it
                            // as well (see [ChatInPanel]) — either way to hand.
                            if (r.phase == Together.Phase.Live) {
                                Row(Modifier.padding(horizontal = 20.dp, vertical = 2.dp)) {
                                    TalkButtons(Together.inCall.collectAsState().value)
                                }
                            }
                            SectionHeader("Settings")
                            RoomSettings(r, Modifier.padding(horizontal = 8.dp, vertical = 4.dp))
                            Spacer(Modifier.height(12.dp))
                        }
                        // The chat, from wherever in the app the jam left off.
                        val unread = r.chat.count { !it.mine && !it.system && it.id.isNotEmpty() && it.id !in r.readMine }
                        FilledTonalButton(
                            onClick = { chatOpen = true },
                            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                        ) {
                            Icon(ImageVector.vectorResource(AppIcons.Chat), null, Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                if (unread > 0) com.opentune.i18n.Tr.f("Chat — {0} new", unread) else "Chat",
                                Modifier.weight(1f),
                            )
                            Icon(ImageVector.vectorResource(AppIcons.KeyboardArrowLeft), null, Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

/**
 * What's playing in the room, at the top of the queue's panel: the song,
 * who put it there (nothing, when it arrived on its own — a radio rolling
 * on), and how far in the room is. No controls: it says, it doesn't steer.
 */
@Composable
private fun NowPlayingHeader(r: Together.Room) {
    val t = r.track ?: return
    val scheme = MaterialTheme.colorScheme
    // The room's place in the song, read between the host's heartbeats so the
    // bar walks instead of stepping.
    var now by remember { mutableStateOf(System.currentTimeMillis()) }
    LaunchedEffect(r.playing) {
        while (true) {
            now = System.currentTimeMillis()
            kotlinx.coroutines.delay(if (r.playing) 500 else java.lang.Long.MAX_VALUE)
        }
    }
    val total = remember(t.length) { t.length?.let { l -> l.split(":").fold(0L) { acc, s -> acc * 60 + (s.toLongOrNull() ?: 0L) } * 1000 } ?: 0L }
    val at = r.nowMs(now).coerceAtLeast(0)
    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Artwork(t.thumb, Modifier.size(44.dp), AppShapes.small)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(t.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    t.by?.let { by ->
                        Box(Modifier.clip(CircleShape).background(avatarColor(by)).padding(horizontal = 7.dp, vertical = 1.dp)) {
                            Text(by, style = MaterialTheme.typography.labelSmall, color = Color(0xFF0B0B10), maxLines = 1)
                        }
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(
                        if (r.hostPrivate) com.opentune.i18n.Tr.t("Playing something of their own") else t.artist,
                        style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
                if (total > 0 && !r.hostPrivate) {
                    Spacer(Modifier.height(6.dp))
                    Box(Modifier.fillMaxWidth().height(3.dp).clip(CircleShape).background(scheme.surfaceContainerHighest)) {
                        Box(
                            Modifier.fillMaxWidth((at.toFloat() / total).coerceIn(0f, 1f)).fillMaxHeight()
                                .clip(CircleShape).background(scheme.primary),
                        )
                    }
                }
            }
            if (total > 0 && !r.hostPrivate) {
                Spacer(Modifier.width(10.dp))
                Text(
                    com.opentune.i18n.Tr.f("{0} / {1}", clock(at), t.length ?: ""),
                    style = MaterialTheme.typography.labelSmall, color = scheme.onSurfaceVariant,
                )
            }
        }
        RowDivider()
    }
}

/** Milliseconds as m:ss, the way a player says them. */
private fun clock(ms: Long): String {
    val s = ms / 1000
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

/**
 * The room's queue, in the panel: each row with a handle (see
 * [QueueRowRoom]) in place of the old up-and-down arrows, so a song moves
 * from anywhere in the queue to anywhere else in one drag.
 */
@Composable
private fun QueueInPanel(
    r: Together.Room,
    scroll: ScrollState,
    viewport: () -> Pair<Float, Float>,
    onCarrying: (Boolean) -> Unit,
) {
    // A local copy of the order, so a drag can move rows before the room
    // hears of it; it follows the room whenever no drag is going on.
    val order = remember { mutableStateListOf<Int>() }
    var dragging by remember { mutableStateOf<Int?>(null) }
    var dragY by remember { mutableFloatStateOf(0f) }
    // The row being carried, measured as it is: songs step by their own
    // height, whatever the row happens to be, not a guessed one.
    var rowPx by remember { mutableFloatStateOf(0f) }
    // Where the carried row sits on screen — its own place, reported as it
    // moves (see [QueueRowRoom]) — so the scroll can walk along under it.
    val carriedY = remember { mutableFloatStateOf(Float.NaN) }
    LaunchedEffect(r.queue) {
        if (dragging == null) { order.clear(); order.addAll(r.queue.indices) }
    }
    LaunchedEffect(dragging) {
        // Dropped (or a drag that never lifted a finger): the order goes back
        // to the room's own, so whatever the room did while the row was held
        // shows as it stands now.
        if (dragging == null) { order.clear(); order.addAll(r.queue.indices) }
    }
    // The carry: while a row is held against the top or the bottom of the
    // panel's scroll, the scroll walks that way — the row held still under
    // the finger while the list slides beneath it, so a song is carried any
    // distance in one go, and the drag itself goes on undisturbed (the row
    // is never re-laid while it's held: re-ordering under the finger was what
    // ended the carry a row at a time, the drag dying with every step).
    val density = androidx.compose.ui.platform.LocalDensity.current
    LaunchedEffect(dragging) {
        val idx = dragging ?: return@LaunchedEffect
        val band = with(density) { 96.dp.toPx() }
        while (true) {
            androidx.compose.runtime.withFrameNanos { }
            val y = carriedY.floatValue
            if (y.isNaN()) continue
            val (top, bottom) = viewport()
            val dy = when {
                y < top + band -> (y - top - band) * 0.2f
                y > bottom - band -> (y - bottom + band) * 0.2f
                else -> 0f
            }
            if (dy != 0f) {
                val walked = scroll.scrollBy(dy)
                // The list slid; the row stays where the finger holds it, so
                // what it slid by becomes part of the carry.
                dragY += walked
            }
        }
    }
    order.forEachIndexed { place, idx ->
        val t = r.queue.getOrNull(idx) ?: return@forEachIndexed
        QueueRowRoom(
            place, t, r.hosting || r.open, last = place == order.lastIndex,
            held = idx == dragging, lift = if (idx == dragging) dragY else 0f,
            onHold = { dragging = idx; carriedY.floatValue = Float.NaN; onCarrying(true) },
            onRowHeight = { rowPx = it },
            onRowY = { y -> carriedY.floatValue = y },
            onDrag = { dy -> dragY += dy },
            onDrop = {
                // Where the row lands, by whole rows carried: one word to the
                // room (the host places it for everyone), the order read back
                // from the room as it stands now.
                if (rowPx > 0f) {
                    val steps = (dragY / rowPx).roundToInt()
                    val at = order.indexOf(idx)
                    if (at >= 0) {
                        val to = (at + steps).coerceIn(0, order.lastIndex)
                        if (to != at) Together.moveSong(idx, to)
                    }
                }
                dragging = null
                dragY = 0f
                order.clear(); order.addAll(r.queue.indices)
                onCarrying(false)
            },
        )
        if (place != order.lastIndex) RowDivider()
    }
}

/**
 * The chat inside the queue's panel (see [QueuePanel]) — a whole chat, the
 * way a message app lays one out: who's in the room and the call above it,
 * the last read lines with every unread one under them (thirty read now,
 * so a conversation scrolls like a conversation), each of them answering,
 * reacting and copying under a held finger — and the writing box lives
 * below the chat itself (see [PanelComposer]), not behind it.
 */
@Composable
private fun ChatInPanel(
    r: Together.Room,
    replying: Together.ChatLine?,
    onReplying: (Together.ChatLine?) -> Unit,
    onSettings: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    // The last thirty lines this phone has read, and every unread one — the
    // whole of what hasn't been seen, so nothing is missed, without dragging
    // the whole conversation along.
    val lines = remember(r.chat, r.readMine) {
        val out = mutableListOf<Together.ChatLine>()
        var kept = 0
        for (line in r.chat.asReversed()) {
            val read = line.mine || line.system || line.id.isEmpty() || line.id in r.readMine
            if (!read) out += line
            else if (kept < 30) { out += line; kept++ }
        }
        out.asReversed()
    }
    val list = androidx.compose.foundation.lazy.rememberLazyListState()
    // Open, it's read — and stays read as the room goes on talking while the
    // panel is open (see [Msg.Read]).
    LaunchedEffect(r.chat.size) { Together.readChatNow() }
    // Opened on the conversation's end, like a message app; new lines land
    // in sight rather than quietly below the fold.
    LaunchedEffect(r.code.raw, lines.isEmpty()) { if (lines.isNotEmpty()) list.scrollToItem(lines.lastIndex) }
    LaunchedEffect(r.chat.size) { if (lines.isNotEmpty()) list.animateScrollToItem(lines.lastIndex) }
    Column(modifier.fillMaxWidth()) {
        // Who's here, the call, and the room's settings — the chat's own
        // header, as a message app lays it: people first, the tools after.
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Faces(r.members, emptySet())
            Spacer(Modifier.width(8.dp))
            Text(
                com.opentune.i18n.Tr.f("{0} in the room", r.members.size),
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            if (r.phase == Together.Phase.Live) TalkButtons(Together.inCall.collectAsState().value)
            else Spacer(Modifier.width(8.dp))
            // The room's settings live in the queue's tab: a gear in the chat's
            // own header walks there, so the chat never has to be left for them.
            IconButton(onClick = onSettings, Modifier.size(34.dp)) {
                Icon(ImageVector.vectorResource(AppIcons.Tune), "Settings", Modifier.size(17.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.surfaceContainerHighest)
        if (lines.isEmpty()) {
            Text(
                "Nothing said yet in this room.",
                Modifier.padding(horizontal = 20.dp, vertical = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                state = list,
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 6.dp),
            ) {
                items(lines, key = { it.id.ifEmpty { it.at.toString() + ":" + it.text.hashCode() } }) { line ->
                    ChatBubble(line, r) { l -> onReplying(l) }
                }
            }
        }
    }
}

/**
 * What the room's DJ takes, listed above the box while a message starts with
 * "/" or "@" (see [DjCommands]): the commands the host allows, or that there
 * are none. A word that turns out not to be a command is sent as plain text.
 */
@Composable
private fun CommandHints(r: Together.Room) {
    val asks = com.opentune.data.together.DjCommands.enabled(r.dj)
    val lines = if (asks.isEmpty()) listOf(com.opentune.i18n.Tr.t("The DJ is off in this room")) else asks.map { (cmd, what) -> "$cmd — $what" }
    Column(Modifier.fillMaxWidth().padding(start = 4.dp, bottom = 4.dp)) {
        lines.forEach { line ->
            Text(line, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/**
 * The panel chat's writing box (see [ChatInPanel]): what it answers above
 * it, stickers to hand, and the line itself — the same box the room's own
 * page carries, sized for the panel it lives in.
 */
@Composable
private fun PanelComposer(
    r: Together.Room,
    replying: Together.ChatLine?,
    onReplying: (Together.ChatLine?) -> Unit,
    onStickers: () -> Unit = {},
) {
    var text by rememberSaveable { mutableStateOf("") }
    // The "is writing" sign: said when it starts and when it stops, and
    // again every few seconds while it goes on (see the room's own box).
    var writing by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(writing) { while (writing) { delay(6_000); Together.type(true) } }
    val stopped = { if (writing) { writing = false; Together.type(false) }; Unit }
    val send = {
        Together.say(text, reply = replying?.let { Together.replyTo(it) })
        text = ""; onReplying(null); stopped()
    }
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp)) {
        replying?.let { quoted ->
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    .clip(AppShapes.small)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, AppShapes.small)
                    .padding(start = 10.dp, end = 4.dp, top = 5.dp, bottom = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.width(3.dp).height(30.dp).clip(CircleShape).background(avatarColor(quoted.name)))
                Spacer(Modifier.width(10.dp))
                Column(Modifier.weight(1f)) {
                    Text(quoted.name, style = MaterialTheme.typography.labelMedium, color = avatarColor(quoted.name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(quoted.preview(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = { onReplying(null) }, Modifier.size(32.dp)) {
                    Icon(ImageVector.vectorResource(AppIcons.Close), "Stop replying", Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
        if (r.phase == Together.Phase.Live && com.opentune.data.together.DjCommands.looksLikeCommand(text)) CommandHints(r)
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onStickers, Modifier.size(38.dp)) {
                Icon(ImageVector.vectorResource(AppIcons.Image), "Stickers", tint = MaterialTheme.colorScheme.primary)
            }
            BasicTextField(
                text,
                { m ->
                    text = m.take(2000)
                    if (m.isNotBlank() && !writing) { writing = true; Together.type(true) }
                    else if (m.isBlank()) stopped()
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardActions = KeyboardActions(onDone = { send() }),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                decorationBox = { field ->
                    Box(Modifier.padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) { field() }
                },
            )
            Spacer(Modifier.width(6.dp))
            FilledIconButton(onClick = send, Modifier.size(40.dp), enabled = text.isNotBlank() || replying != null) {
                Icon(ImageVector.vectorResource(AppIcons.Send), "Send")
            }
        }
        // Who's writing, right under the box they're writing in (see the
        // room's own box): the last sign is held while it fades out, so a
        // leaving text never reads an empty list.
        val writers = r.members.filter { it.id in r.typing && it.id != r.myId }.map { it.name }
        val writing = when (writers.size) {
            0 -> null
            1 -> com.opentune.i18n.Tr.f("{0} is writing…", writers[0])
            2 -> com.opentune.i18n.Tr.f("{0} and {1} are writing…", writers[0], writers[1])
            else -> com.opentune.i18n.Tr.f("{0} and {1} more are writing…", writers[0], writers.size - 1)
        }
        var heldWriting by remember { mutableStateOf("") }
        if (writing != null) heldWriting = writing
        androidx.compose.animation.AnimatedVisibility(writing != null) {
            Text(
                heldWriting,
                Modifier.padding(start = 10.dp, bottom = 4.dp),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

/**
 * One song waiting in the room's queue: its place, itself, who added it,
 * and a handle (see [QueueInPanel]) that carries it anywhere in one drag —
 * up, down, as far as the finger goes, the list walking along when the carry
 * reaches its ends. The handle owns its touch whole (the press itself is
 * claimed, so the scroll behind never takes the gesture for its own), and
 * where it's let go is where the song stays. The handle only shows where
 * dragging does something (see [Room.open], [Room.hosting]); otherwise a
 * number says the place.
 */
@Composable
private fun QueueRowRoom(
    place: Int,
    t: Track,
    canEdit: Boolean,
    last: Boolean,
    held: Boolean = false,
    lift: Float = 0f,
    onHold: () -> Unit = {},
    onRowHeight: (Float) -> Unit = {},
    onRowY: (Float) -> Unit = {},
    onDrag: (Float) -> Unit = {},
    onDrop: () -> Unit = {},
) {
    val haptics = com.opentune.ui.components.rememberHaptics()
    Row(
        Modifier
            .fillMaxWidth()
            .zIndex(if (held) 1f else 0f)
            // While held, the row goes where the finger takes it as a real
            // move of its own — not a mere paint — so its place on screen
            // (see [onRowY]) is the truth the carry walks by.
            .onGloballyPositioned {
                if (held) {
                    onRowHeight(it.size.height.toFloat())
                    onRowY(it.boundsInRoot().top)
                }
            }
            .offset { IntOffset(0, if (held) lift.roundToInt() else 0) }
            .shadow(if (held) 8.dp else 0.dp, AppShapes.small)
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .graphicsLayer {
                val rise = if (held) 1.03f else 1f
                scaleX = rise; scaleY = rise
            }
            .background(if (held) MaterialTheme.colorScheme.surfaceContainerHigh else Color.Transparent, AppShapes.small),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (canEdit) {
            // The handle, then the number: which song it is stays said (the
            // number was always good), and the handle beside it carries it.
            // The touch target is a whole 44dp — the 22dp dot alone was a hard
            // thing to land a finger on, and half the "it won't drag" was only
            // the miss.
            Box(
                Modifier.size(44.dp).clip(CircleShape)
                    .pointerInput(t.id) {
                        awaitEachGesture {
                            // The whole carry belongs to the handle alone: the
                            // press itself is claimed, so the list under it can
                            // never take the gesture for a scroll — the row
                            // follows the finger from the first pixel, up or
                            // down, as far as it's carried.
                            val down = awaitFirstDown(requireUnconsumed = false)
                            down.consume()
                            onHold()
                            var carried = false
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    event.changes.forEach { change ->
                                        val delta = change.positionChange()
                                        if (delta != Offset.Zero) {
                                            change.consume()
                                            if (!carried) { carried = true; haptics.tick() }
                                            onDrag(delta.y)
                                        }
                                    }
                                    if (!event.changes.any { it.pressed }) break
                                }
                            } finally {
                                onDrop()
                            }
                        }
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    ImageVector.vectorResource(AppIcons.DragHandle), "Drag to move",
                    Modifier.size(15.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(6.dp))
        }
        Text("${place + 1}", Modifier.width(22.dp), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        Artwork(t.thumb, Modifier.size(42.dp), AppShapes.small)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(t.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(t.artist, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                t.by?.let { by ->
                    Spacer(Modifier.width(6.dp))
                    Box(Modifier.clip(CircleShape).background(avatarColor(by)).padding(horizontal = 7.dp, vertical = 1.dp)) {
                        Text(by, style = MaterialTheme.typography.labelSmall, color = Color(0xFF0B0B10), maxLines = 1)
                    }
                }
            }
        }
        IconButton(onClick = { Together.removeSong(t) }, modifier = Modifier.size(36.dp)) {
            Icon(ImageVector.vectorResource(AppIcons.DeleteOutline), "Remove from the queue", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

/**
 * The sticker picker: this phone's pack to send with a tap, more to import
 * from what a sticker app exports (or any picture), and a GIF by its URL.
 */
@Composable
private fun StickerSheet(onDismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val pack by Stickers.stickers.collectAsState()
    val pick = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) scope.launch {
            val n = Stickers.import(context, uris)
            com.opentune.data.Pills.info(if (n == 0) "Couldn't add those" else com.opentune.i18n.Tr.f("{0} stickers added", n), context)
        }
    }
    // A sticker pack, whole: a folder picked once (a sticker app's files, WhatsApp's
    // own sticker folder) brings in every picture inside it.
    val pickFolder = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) scope.launch {
            val n = Stickers.importTree(context, uri)
            com.opentune.data.Pills.info(
                when {
                    n == 1 -> "1 sticker added"
                    n == 0 -> "No pictures in that folder"
                    else -> com.opentune.i18n.Tr.f("{0} stickers added", n)
                },
                context,
            )
        }
    }
    var gifUrl by remember { mutableStateOf("") }
    var resolving by remember { mutableStateOf(false) }
    // The two ways of saying something without words: this phone's own pack,
    // and GIFs found by searching, without touching a link.
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var query by rememberSaveable { mutableStateOf("") }
    var results by remember { mutableStateOf<List<String>>(emptyList()) }
    // How deep into the search the sheet already is — the last page's own
    // "next" token — and whether there's more to bring (see [GifLinks.searchPage]).
    var gifPos by remember { mutableStateOf<String?>(null) }
    var gifMore by remember { mutableStateOf(false) }
    var searching by remember { mutableStateOf(false) }
    // A folder's own path, typed by hand: for phones whose folder picker won't
    // pick folders (MIUI's file manager among them).
    var folderPath by rememberSaveable { mutableStateOf("") }
    fun send(bytes: ByteArray) {
        onDismiss()
        sendImageToChat(bytes, context, scope)
    }
    fun importDone(n: Int) {
        com.opentune.data.Pills.info(
            when {
                n == 1 -> "1 sticker added"
                n == 0 -> "Nothing to add there"
                else -> com.opentune.i18n.Tr.f("{0} stickers added", n)
            },
            context,
        )
    }
    fun findGifs() {
        if (searching || query.isBlank()) return
        searching = true
        scope.launch {
            // The first page, and where the one after it waits: the search's
            // own token, kept for the grid's end to take up (see
            // [GifLinks.searchPage]).
            gifPos = null
            val first = GifLinks.searchPage(query, null)
            val came = first?.gifs?.size ?: 0
            com.opentune.data.together.JamLog.event("gif", "the picker searched for \"$query\": $came came${if (first?.next == null) ", the last of it" else ""}")
            results = first?.gifs ?: emptyList()
            gifPos = first?.next
            gifMore = first?.next != null
            searching = false
        }
    }
    fun moreGifs() {
        if (searching || !gifMore || query.isBlank()) return
        searching = true
        scope.launch {
            // The token this page was asked with, before it moves on.
            val before = gifPos
            val page = GifLinks.searchPage(query, gifPos)
            if (page == null || page.gifs.isEmpty()) gifMore = false
            else {
                // What this page had that the search hadn't already shown: a
                // page sometimes carries a picture the last one did too.
                val fresh = page.gifs.filter { it !in results }
                val said = "after " + before + ": " + page.gifs.size + " came, " + fresh.size + " new (" + (results.size + fresh.size) + " shown)" + (if (page.next == null) ", the last of it" else "")
                com.opentune.data.together.JamLog.event("gif", "the picker's page $said")
                gifPos = page.next
                results = results + fresh
                // The search is done when nothing new came, or the token came
                // back the one it was asked with — asking again would only
                // reload the same GIFs, which was what deep scrolling saw.
                gifMore = fresh.isNotEmpty() && page.next != null && page.next != before
            }
            searching = false
        }
    }
    com.opentune.ui.components.FloatingDialog(
        onDismissRequest = onDismiss,
        title = { Text("Stickers") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Stickers", "GIFs").forEachIndexed { i, label ->
                        val chosen = tab == i
                        val ink = if (chosen) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        Row(
                            Modifier.clip(CircleShape)
                                .background(if (chosen) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest)
                                .clickable { tab = i }
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                ImageVector.vectorResource(if (i == 0) AppIcons.Image else AppIcons.Search),
                                null, Modifier.size(16.dp), tint = ink,
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(label, style = MaterialTheme.typography.labelLarge, color = ink)
                        }
                    }
                }
                if (tab == 0) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "Tap one to send it. Stickers live on this phone and go with each message, sealed like the chat.",
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        // The pack's own count, said out loud: what's in it can
                        // be told from what only seems to be.
                        Text(
                            com.opentune.i18n.Tr.f("{0} here", pack.size),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (pack.isEmpty()) {
                        Text(
                            "Nothing imported yet. Sticker apps' files, saved GIFs, any picture: Import adds them here.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        // The pack's own window: bounded, and scrolling on its
                        // own, so a pack of any size stays inside the sheet
                        // with everything else still reachable below it.
                        LazyVerticalGrid(
                            GridCells.Fixed(4),
                            Modifier.fillMaxWidth().heightIn(max = 340.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            items(pack, key = { it.id }) { s ->
                                StickerFromFile(s, Modifier) { send(it) }
                            }
                        }
                    }
                    Button(onClick = {
                        pick.launch(arrayOf("image/*"))
                    }, Modifier.fillMaxWidth()) {
                        Icon(ImageVector.vectorResource(AppIcons.Add), null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Import stickers")
                    }
                    FilledTonalButton(
                        onClick = {
                            runCatching { pickFolder.launch(null) }
                        },
                        Modifier.fillMaxWidth(),
                    ) {
                        Icon(ImageVector.vectorResource(AppIcons.Folder), null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("Import a whole folder")
                    }
                    // WhatsApp's own stickers, read straight off the storage where
                    // the picker can't be asked: the folder either is there or it
                    // isn't. When it isn't — a layout this phone doesn't keep, or
                    // stickers that live in WhatsApp's own pocket (favourites
                    // stay there, and no app can read them) — the folder picker
                    // is opened for the sticker folder to be pointed at by hand.
                    FilledTonalButton(
                        onClick = {
                            scope.launch {
                                val dir = Stickers.whatsappFolder()
                                if (dir == null) {
                                    com.opentune.data.Pills.info("No WhatsApp sticker folder — point me to it", context)
                                    runCatching { pickFolder.launch(null) }
                                }
                                else importDone(Stickers.importFolder(context, dir.absolutePath))
                            }
                        },
                        Modifier.fillMaxWidth(),
                    ) {
                        Icon(ImageVector.vectorResource(AppIcons.Chat), null, Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text("WhatsApp stickers")
                    }
                    HorizontalDivider()
                    Text("A folder by its path, when the picker won't pick folders:", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(
                            folderPath, { folderPath = it }, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            modifier = Modifier.weight(1f).height(ISLAND_ROW)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                            decorationBox = { field ->
                                Box(Modifier.padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
                                    if (folderPath.isEmpty()) Text("/storage/emulated/0/…", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    field()
                                }
                            },
                        )
                        Spacer(Modifier.width(6.dp))
                        FilledIconButton(
                            onClick = {
                                val p = folderPath
                                folderPath = ""
                                scope.launch { importDone(Stickers.importFolder(context, p)) }
                            },
                            enabled = folderPath.isNotBlank(),
                            modifier = Modifier.size(ISLAND_ROW),
                        ) { Icon(ImageVector.vectorResource(AppIcons.Folder), "Add the folder") }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(
                            query, { query = it }, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { findGifs() }),
                            modifier = Modifier.weight(1f).height(ISLAND_ROW)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                            decorationBox = { field ->
                                Box(Modifier.padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
                                    if (query.isEmpty()) Text("cats, dancing, hello…", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    field()
                                }
                            },
                        )
                        Spacer(Modifier.width(6.dp))
                        FilledIconButton(
                            onClick = { findGifs() },
                            enabled = query.isNotBlank() && !searching,
                            modifier = Modifier.size(ISLAND_ROW),
                        ) {
                            if (searching) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Icon(ImageVector.vectorResource(AppIcons.Search), "Search GIFs")
                        }
                    }
                    // No row of its own for the search: it came and went above the
                    // grid with every page, and the grid jumping under the finger
                    // looked like the whole thing starting over. The grid's own
                    // footer says it (see the item at the end of it).
                    if (results.isEmpty()) {
                        Text(
                            "Search Tenor's GIFs from here: no link, no account, nothing to sign up for.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        // The grid's own scroll, watched: near its end the next
                        // page of the search is brought without being asked —
                        // the search goes on for as long as it has more.
                        val gifs = androidx.compose.foundation.lazy.grid.rememberLazyGridState()
                        val nearEnd by androidx.compose.runtime.derivedStateOf {
                            gifs.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0 >= results.size - 6
                        }
                        androidx.compose.runtime.LaunchedEffect(nearEnd, gifMore, searching) {
                            if (nearEnd && gifMore && !searching) moreGifs()
                        }
                        LazyVerticalGrid(
                            GridCells.Fixed(3),
                            Modifier.fillMaxWidth().heightIn(max = 360.dp),
                            state = gifs,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            items(results, key = { it }) { url ->
                                GifImage(
                                    url,
                                    Modifier.aspectRatio(1f)
                                        .background(MaterialTheme.colorScheme.surfaceContainerHighest, AppShapes.small),
                                ) { onDismiss(); Together.say("", gif = url) }
                            }
                            if (gifMore && results.isNotEmpty()) {
                                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                                    Box(Modifier.fillMaxWidth().padding(10.dp), contentAlignment = Alignment.Center) {
                                        if (searching) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                                        else Text("Bring more", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            } else {
                                item(span = { androidx.compose.foundation.lazy.grid.GridItemSpan(3) }) {
                                    Box(Modifier.fillMaxWidth().padding(10.dp), contentAlignment = Alignment.Center) {
                                        Text("No more GIFs for this search", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    HorizontalDivider()
                    Text("Or paste any GIF's address, as shared by the browser:", style = MaterialTheme.typography.bodyMedium)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        BasicTextField(
                            gifUrl, { gifUrl = it }, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                            modifier = Modifier.weight(1f).height(ISLAND_ROW)
                                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                            decorationBox = { field ->
                                Box(Modifier.padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
                                    if (gifUrl.isEmpty()) Text("https://…gif", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    field()
                                }
                            },
                        )
                        Spacer(Modifier.width(6.dp))
                        FilledIconButton(
                            onClick = {
                                val u = gifUrl.trim()
                                gifUrl = ""
                                if (u.startsWith("http://") || u.startsWith("https://")) {
                                    // What's shared is often the page around the GIF, not the GIF;
                                    // what's sent is the GIF itself (see GifLinks), so no one else
                                    // has to make sense of a page address either.
                                    scope.launch {
                                        resolving = true
                                        val direct = GifLinks.resolve(u)
                                        resolving = false
                                        if (direct == null) com.opentune.data.Pills.info("Couldn't find a GIF in that link", context)
                                        else { onDismiss(); Together.say("", gif = direct) }
                                    }
                                }
                            },
                            enabled = gifUrl.isNotBlank() && !resolving,
                            modifier = Modifier.size(ISLAND_ROW),
                        ) {
                            if (resolving) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                            else Icon(ImageVector.vectorResource(AppIcons.Send), "Send the GIF")
                        }
                    }
                }
            }
        },
        confirmButton = { com.opentune.ui.components.SheetButton("Close", onClick = onDismiss, closes = true) },
    )
}

/**
 * A sticker in the pack's grid, as the pack sees it: itself, drawn moving
 * (see [StickerArt]). The grid is lazy, so only the stickers on screen are
 * ever read and decoded — a whole pack scrolls as light as a few.
 */
@Composable
private fun StickerFromFile(sticker: Stickers.Sticker, modifier: Modifier = Modifier, onSend: (ByteArray) -> Unit) {
    val bytes by androidx.compose.runtime.produceState<ByteArray?>(null, sticker.id) {
        value = Stickers.bytes(sticker.id)
    }
    val context = LocalContext.current
    Box(
        modifier.aspectRatio(1f).clip(AppShapes.small).background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .clickable(onClickLabel = "Send sticker") {
                // A sticker that won't read — gone, or heavier than the pack
                // carries — is said so, not passed over in silence.
                if (bytes != null) onSend(bytes!!)
                else com.opentune.data.Pills.info("Couldn't read that one — it may have been cleaned away", context)
            },
        contentAlignment = Alignment.Center,
    ) {
        val b = bytes
        if (b != null) StickerArt(b, Modifier.fillMaxSize().padding(4.dp))
        else Icon(
            ImageVector.vectorResource(AppIcons.Image), null, Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
        )
    }
}

/**
 * A sticker as it's seen: bytes drawn by the system's own decoder, which is
 * what keeps a GIF or an animated WebP moving (an [android.widget.ImageView]
 * starts it by itself). Decoded off the main thread, once per sticker.
 */
@Composable
private fun StickerArt(bytes: ByteArray, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    val context = LocalContext.current
    val drawable by androidx.compose.runtime.produceState<android.graphics.drawable.Drawable?>(null, bytes) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                if (android.os.Build.VERSION.SDK_INT >= 28) {
                    android.graphics.ImageDecoder.decodeDrawable(android.graphics.ImageDecoder.createSource(bytes))
                } else {
                    android.graphics.drawable.BitmapDrawable(context.resources, android.graphics.BitmapFactory.decodeByteArray(bytes, 0, bytes.size))
                }
            }.getOrNull()
        }
    }
    Box(
        modifier.then(if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)),
        contentAlignment = Alignment.Center,
    ) {
        val d = drawable
        if (d != null) {
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { ctx -> android.widget.ImageView(ctx) },
                update = {
                    it.setImageDrawable(d)
                    // A moving picture doesn't start itself: AnimatedImageDrawable
                    // waits to be told, and nobody else here tells it.
                    if (d is android.graphics.drawable.AnimatedImageDrawable) d.start()
                },
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

/**
 * A GIF by its URL, fetched on this phone's connection and drawn like a
 * sticker. A shared link is often the page around the GIF rather than the
 * GIF itself, so the address is resolved first (see [GifLinks]); a GIF that
 * won't load says so and tries again when tapped, rather than spinning
 * forever.
 */
@Composable
private fun GifImage(url: String, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) {
    var attempt by remember(url) { mutableStateOf(0) }
    var failed by remember(url) { mutableStateOf(false) }
    val bytes by androidx.compose.runtime.produceState<ByteArray?>(null, url, attempt) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) { fetchGif(url) } ?: run {
            com.opentune.data.together.JamLog.event("gif", "couldn't fetch ${url.take(80)}")
            null
        }
    }
    // A GIF that's been loading for a while without landing says so and offers itself again,
    // rather than spinning forever (see the comment above).
    androidx.compose.runtime.LaunchedEffect(url, attempt) {
        kotlinx.coroutines.delay(15_000)
        if (bytes == null) failed = true
    }
    val b = bytes
    when {
        b != null -> StickerArt(b, modifier, onClick)
        failed -> Row(
            modifier.then(Modifier.clip(AppShapes.small)),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                Modifier.clickable { failed = false; attempt++ },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(ImageVector.vectorResource(AppIcons.Link), "GIF", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.width(6.dp))
                Text("Tap to load", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        else -> Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) }
    }
}

/**
 * GIFs already fetched, by address. A bubble that scrolls off the screen and
 * back is drawn again from nothing, and used to fetch its GIF again — the
 * picture restarting from its first frame each time the chat was scrolled.
 * Kept here, the second drawing has the bytes at once. Room for a screenful
 * of them; the oldest go first.
 */
private val gifBytes = object : LinkedHashMap<String, ByteArray>(32, 0.75f, true) {
    override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, ByteArray>?): Boolean = size > 24
}

/** The GIF's bytes at [url]: the address resolved (see [GifLinks]), fetched small, and checked to really be a picture. */
private suspend fun fetchGif(url: String): ByteArray? = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
    synchronized(gifBytes) { gifBytes[url] }?.let { return@withContext it }
    runCatching {
        val direct = GifLinks.resolve(url) ?: return@runCatching null
        // Tenor's full-size GIFs run past 6MB (one measured: 12.8MB), and a cap
        // there was a GIF that "kept loading" and never came. The search now sends
        // the middle size (see [GifLinks.searchPage]); this cap only stops a truly
        // unreasonable file.
        com.opentune.data.Http.client.newBuilder().callTimeout(30, java.util.concurrent.TimeUnit.SECONDS).build()
            .newCall(okhttp3.Request.Builder().url(direct).header("User-Agent", "Mozilla/5.0 (Android)").build()).execute().use { r ->
            if (!r.isSuccessful) return@runCatching null
            val body = r.body ?: return@runCatching null
            val out = java.io.ByteArrayOutputStream()
            body.byteStream().use { s ->
                val buf = ByteArray(16 * 1024)
                while (true) {
                    val n = s.read(buf)
                    if (n < 0) break
                    if (out.size() + n > 20 * 1024 * 1024) return@runCatching null
                    out.write(buf, 0, n)
                }
            }
            val bytes = out.toByteArray()
            // Whatever came, it has to be a picture: GIF, WebP, PNG or JPEG, by its own first bytes.
            val magic = bytes.size >= 12 && (
                String(bytes, 0, 6, Charsets.US_ASCII) == "GIF89a" ||
                    String(bytes, 0, 4, Charsets.US_ASCII) == "RIFF" ||
                    bytes[0] == 0x89.toByte() && bytes[1] == 0x50.toByte() ||
                    bytes[0] == 0xFF.toByte() && bytes[1] == 0xD8.toByte()
                )
            if (magic) bytes else null
        }
    }.getOrNull()?.also { bytes -> synchronized(gifBytes) { gifBytes[url] = bytes } }
}

/** A sticker tapped in the chat, as big as the screen allows; tapped again, it goes away. */
@Composable
private fun StickerEnlarged(bytes: ByteArray, onDismiss: () -> Unit) {
    androidx.compose.ui.window.Dialog(onDismissRequest = onDismiss) {
        Box(Modifier.fillMaxSize().clickable { onDismiss() }, contentAlignment = Alignment.Center) {
            StickerArt(bytes, Modifier.fillMaxWidth(0.85f).aspectRatio(1f))
        }
    }
}

/** The room's switches, in one card: the host's for the room, a guest's for themselves. */
@Composable
private fun RoomSettings(r: Together.Room, modifier: Modifier = Modifier) {
    Column(modifier.then(Modifier.padding(vertical = GAP)).roomCard()) {
        if (r.hosting) {
            ToggleRow(
                "Everyone can control playback", r.open, { Together.setOpen(it) },
                summary = if (r.open) "Guests can play, pause, seek and skip" else "Guests can add songs; only you play, pause and skip",
                icon = ImageVector.vectorResource(AppIcons.SportsEsports),
            )
            RowDivider()
            ToggleRow(
                "Ask before letting people in", r.askToJoin, { Together.setAskToJoin(it) },
                summary = if (r.askToJoin) "People with the code wait until you let them in" else "Anyone with the code comes straight in",
                icon = ImageVector.vectorResource(AppIcons.HowToReg),
            )
            RowDivider()
            // The DJ: on, and people ask it for music from the chat with "/" or "@"
            // at the very start of a message (see DjCommands); what it adds goes after
            // the songs asked for by hand, under its own name.
            val dj = r.dj ?: Together.dj
            ToggleRow(
                "The DJ", dj.on, { Together.setDj(dj.copy(on = it)) },
                summary = if (dj.on) "People ask it for music from the chat with / or @ at the start of a message. What it adds goes after the songs asked for by hand, under its own name" else "Off: no commands, and nothing of it in the chat",
                icon = ImageVector.vectorResource(AppIcons.QueueMusic),
            )
            if (dj.on) {
                RowDivider()
                ToggleRow(
                    "Queues by command", dj.queue, { Together.setDj(dj.copy(queue = it)) },
                    summary = "/cola 10 reggaeton para bailar adds that many songs like it",
                    icon = ImageVector.vectorResource(AppIcons.QueueMusic),
                )
                RowDivider()
                ToggleRow(
                    "One song by command", dj.song, { Together.setDj(dj.copy(song = it)) },
                    summary = "/cancion and a name, or a piece of the lyric: it confirms with whoever asked before playing it",
                    icon = ImageVector.vectorResource(AppIcons.MusicNote),
                )
                RowDivider()
                ToggleRow(
                    "Keep the queue full", dj.fill, { Together.setDj(dj.copy(fill = it)) },
                    summary = "When a song or less is left, the DJ puts in ten more, going by what played last — instead of the automatic radio",
                    icon = ImageVector.vectorResource(AppIcons.QueueMusic),
                )
            }
        } else {
            val playNow by Together.picksPlayNow.collectAsState()
            ToggleRow(
                "Picking a song plays it now", playNow, { Together.setPicksPlayNow(it) },
                summary = when {
                    !playNow -> "Off: songs you pick go into the room's queue"
                    r.open -> "On: a song you pick starts for everyone"
                    else -> com.opentune.i18n.Tr.f("On, once {0} lets guests control playback. Until then songs go into the queue", r.hostName ?: com.opentune.i18n.Tr.t("the host"))
                },
                icon = ImageVector.vectorResource(AppIcons.PlaylistPlay),
            )
        }
    }
}

/**
 * The house's own upload server, as a card for the app's settings (see
 * [GifLinks.ownHost] and SERVIDOR-DEBIAN.md): its address, saved — every
 * sticker and GIF then travels by the house's own wire first, before the
 * public hosts. Empty takes it back to the public ones.
 */
/**
 * The jam's own server (see SERVIDOR-DEBIAN.md): the house's tunnel the rooms travel by, with
 * its address and token — the jam's own, kept apart from the music proxy's (which is for the
 * sound alone). The host's switch is the one that counts: a guest follows wherever the host is.
 */
@Composable
fun JamTunnelCard() {
    var url by remember { mutableStateOf(Together.jamUrl()) }
    var token by remember { mutableStateOf(Together.jamToken()) }
    val on = remember { mutableStateOf(Together.jamTunnel()) }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).roomCard().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(ImageVector.vectorResource(AppIcons.Dns), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("Jam server", style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Rooms you host can travel by your own server (a Debian behind a Cloudflare tunnel) instead of the public relays: fewer connections, no one else's limits. The address changes each time the tunnel restarts. This is separate from the music proxy.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Field("Server address", url, { url = it }, "https://abc.trycloudflare.com")
        Spacer(Modifier.height(8.dp))
        Field("Token", token, { token = it }, "None")
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("The jam by your tunnel", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Switch(checked = on.value, onCheckedChange = { on.value = it; Together.setJamTunnel(it) })
        }
        Text(
            if (on.value && url.isBlank()) "On, but no address is saved yet: rooms use the public relays until there is one."
            else if (on.value) "Rooms you host travel through your server. Guests follow the host automatically."
            else "Off: rooms use the public relays.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Button(
                onClick = { Together.setJamServer(url, token); url = Together.jamUrl(); token = Together.jamToken() },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) { Text("Save") }
        }
    }
}

/** A labelled one-line text field, in the style of the room's cards. */
@Composable
private fun Field(label: String, value: String, onValue: (String) -> Unit, hint: String) {
    Column {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.height(4.dp))
        BasicTextField(
            value, onValue, singleLine = true,
            textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
            cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
            modifier = Modifier.fillMaxWidth().height(ISLAND_ROW)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
            decorationBox = { field ->
                Box(Modifier.padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) {
                    if (value.isEmpty()) Text(hint, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    field()
                }
            },
        )
    }
}

@Composable
fun FileHostCard() {
    val context = LocalContext.current
    var url by remember { mutableStateOf(GifLinks.ownHost ?: "") }
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).roomCard().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(ImageVector.vectorResource(AppIcons.Dns), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("A server of your own", style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Stickers and GIFs go to a public host. With your own server (see SERVIDOR-DEBIAN.md in the project), they travel by your wire first — leave empty to use the public ones.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            BasicTextField(
                url, { url = it }, singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier.weight(1f).height(ISLAND_ROW)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest, CircleShape),
                decorationBox = { field ->
                    Box(Modifier.padding(horizontal = 18.dp), contentAlignment = Alignment.CenterStart) { field() }
                },
            )
            Spacer(Modifier.width(8.dp))
            Button(
                onClick = { GifLinks.setOwnHost(context, url.ifBlank { null }); url = GifLinks.ownHost ?: "" },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) { Text("Save") }
        }
    }
}

/**
 * The room's own black box, as a card for the app's settings (see [JamLog]):
 * everything that happened inside the jam, said as it happened. Its weight
 * says there's something in it; a file is how it travels — the clipboard
 * cuts long things short. Only there once something has been said.
 */
@Composable
fun JamLogCard() {
    var weight by remember { mutableStateOf(JamLog.weight()) }
    if (weight <= 0L) return
    val context = LocalContext.current
    Column(Modifier.padding(horizontal = 16.dp, vertical = 8.dp).roomCard().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(ImageVector.vectorResource(AppIcons.Article), null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(8.dp))
            Text("What happened in the jam", style = MaterialTheme.typography.bodyLarge)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            com.opentune.i18n.Tr.f("{0} KB of what the jam did", (weight / 1024).coerceAtLeast(1)),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { exportJamLog(context) },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Icon(ImageVector.vectorResource(AppIcons.Download), null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Export")
            }
            OutlinedButton(
                onClick = { JamLog.clear(); weight = JamLog.weight() },
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Icon(ImageVector.vectorResource(AppIcons.Delete), null, Modifier.size(16.dp))
                Spacer(Modifier.width(6.dp))
                Text("Empty")
            }
        }
    }
}

/** Hands the jam's log over as a file — whatever will take files will carry it whole. */
private fun exportJamLog(context: android.content.Context) {
    runCatching {
        val dir = java.io.File(context.cacheDir, "shared").apply { mkdirs() }
        val out = java.io.File(dir, "mytune-jam-log.txt")
        out.writeText(JamLog.text())
        val uri = androidx.core.content.FileProvider.getUriForFile(context, context.packageName + ".share", out)
        val send = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(android.content.Intent.EXTRA_STREAM, uri)
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(android.content.Intent.createChooser(send, null))
    }
}

@Composable
private fun Members(members: List<Member>, myId: String?, canRemove: Boolean, speaking: Set<String> = emptySet()) {
    var removing by remember { mutableStateOf<Member?>(null) }
    val still = AppSettings.ui.collectAsState().value.reduceAnimation
    // Room around each avatar for its speaking ring.
    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
        items(members, key = { it.id }) { m ->
            // Someone new pops in: a small spring up from smaller and clear.
            val shown = remember { Animatable(if (still) 1f else 0f) }
            LaunchedEffect(Unit) { if (!still) shown.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 320f)) }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .then(if (still) Modifier else Modifier.animateItem(fadeInSpec = null, fadeOutSpec = null))
                    .graphicsLayer {
                        val s = 0.6f + 0.4f * shown.value
                        scaleX = s
                        scaleY = s
                        alpha = shown.value.coerceIn(0f, 1f)
                    }
                    .widthIn(max = 76.dp).then(
                        if (canRemove && !m.host) Modifier.clickable { removing = m } else Modifier,
                    ),
            ) {
                Avatar(m.name, 56.dp, speaking = m.id in speaking)
                Spacer(Modifier.height(8.dp))
                Text(m.name, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
                when {
                    m.host && m.id == myId -> Text("Host · You", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    m.host -> Text("Host", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    m.id == myId -> Text("You", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
    removing?.let { m ->
        com.opentune.ui.components.FloatingDialog(
            onDismissRequest = { removing = null },
            title = { Text(com.opentune.i18n.Tr.f("Remove {0}?", m.name)) },
            text = { Text("They leave the room, and the room moves to a new key, so their phone can't follow along or read the chat any more.") },
            confirmButton = { com.opentune.ui.components.SheetButton("Remove", tone = com.opentune.ui.components.SheetTone.Danger, onClick = { Together.remove(m.id); removing = null }) },
            dismissButton = { com.opentune.ui.components.SheetButton("Cancel", onClick = { removing = null }, closes = true) },
        )
    }
}

/**
 * A member's initial in their colour. While they're [speaking], a green
 * ring sits around it, and a second one keeps spreading out from it and
 * fading, like sound.
 */
@Composable
private fun Avatar(name: String, size: androidx.compose.ui.unit.Dp, speaking: Boolean = false) {
    val shown by animateFloatAsState(if (speaking) 1f else 0f, tween(220), label = "speaking")
    val wave = rememberInfiniteTransition(label = "speakingWave")
    val spread by wave.animateFloat(0f, 1f, infiniteRepeatable(tween(1_100), RepeatMode.Restart), label = "spread")
    Box(
        Modifier.size(size)
            .drawBehind {
                if (shown <= 0f) return@drawBehind
                val ring = SPEAKING
                val base = this.size.minDimension / 2 + 4.dp.toPx()
                drawCircle(ring.copy(alpha = shown), radius = base, style = Stroke(3.dp.toPx()))
                drawCircle(ring.copy(alpha = shown * (1f - spread) * 0.7f), radius = base + spread * 9.dp.toPx(), style = Stroke(2.dp.toPx()))
            }
            .background(avatarColor(name), CircleShape),
        contentAlignment = Alignment.Center,
    ) { Text(name.take(1).uppercase(), fontSize = (size.value * 0.4f).sp, fontWeight = FontWeight.Bold, color = Color(0xFF0B0B10)) }
}

private val SPEAKING = Color(0xFF4CD964)

/** Someone who knocked: let them in or turn them away. */
@Composable
private fun RequestRow(m: Member) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Avatar(m.name, 40.dp)
        Spacer(Modifier.width(12.dp))
        Text(m.name, Modifier.weight(1f), style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        OutlinedButton(onClick = { Together.reject(m.id) }) { Text("Reject") }
        Spacer(Modifier.width(8.dp))
        Button(onClick = { Together.approve(m.id) }) { Text("Let in") }
    }
}

/**
 * Records while held: [live] talk, or a voice note sent when let go. Asks
 * for the microphone the first time.
 */
@Composable
private fun HoldToRecord(live: Boolean, modifier: Modifier, content: @Composable (recording: Boolean) -> Unit) {
    val context = LocalContext.current
    val recording by Together.recording.collectAsState()
    val haptics = com.opentune.ui.components.rememberHaptics()
    val ask = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) com.opentune.data.Pills.info("Now hold to record", context)
    }
    Box(
        modifier.pointerInput(live) {
            detectTapGestures(onPress = {
                // Only a real hold starts it: a brush, or a touch that turns into a
                // scroll, lets go (or is taken by the scroll) before this runs out.
                val letGo = kotlinx.coroutines.withTimeoutOrNull(if (live) TALK_HOLD_MS else NOTE_HOLD_MS) { tryAwaitRelease() }
                if (letGo != null) {
                    if (letGo) com.opentune.data.Pills.info(if (live) "Hold to talk" else "Hold to record a voice note", context)
                    return@detectTapGestures
                }
                val granted = androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.RECORD_AUDIO) ==
                    android.content.pm.PackageManager.PERMISSION_GRANTED
                if (!granted) { ask.launch(android.Manifest.permission.RECORD_AUDIO); return@detectTapGestures }
                if (!Together.startVoice(live)) return@detectTapGestures
                haptics.press()
                tryAwaitRelease()
                Together.stopVoice()
                haptics.tick()
            })
        },
        contentAlignment = Alignment.Center,
    ) { content(recording == live) }
}

/** How long the Talk button, and the voice note mic, have to be held before they record. */
private const val TALK_HOLD_MS = 450L
private const val NOTE_HOLD_MS = 300L

private val AVATARS = listOf(0xFFFF8A65, 0xFF4FC3F7, 0xFF9CCC65, 0xFFFFD54F, 0xFFBA68C8, 0xFF4DB6AC, 0xFFF06292, 0xFF7986CB)
private fun avatarColor(name: String) = Color(AVATARS[Math.floorMod(name.hashCode(), AVATARS.size)])

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatBubble(line: Together.ChatLine, r: Together.Room, onReply: ((Together.ChatLine) -> Unit)? = null) {
    if (line.system) {
        Text(
            line.text,
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        return
    }
    val time = remember(line.at) { java.text.DateFormat.getTimeInstance(java.text.DateFormat.SHORT).format(java.util.Date(line.at)) }
    // Held down, a bubble opens its own little menu — the emoji a line can
    // wear, answering it, copying it — the way a message app does it, so
    // copying never leans on fragile text selection again.
    val context = LocalContext.current
    val haptics = com.opentune.ui.components.rememberHaptics()
    var menu by remember { mutableStateOf(false) }
    // Dragging a bubble sideways says what it answers: theirs drag toward
    // the middle from the left, this phone's from the right. The bubble
    // follows the finger a little way and springs back; past half of that
    // little way, it becomes the reply.
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val dragX = remember { Animatable(0f) }
    val reach = with(androidx.compose.ui.platform.LocalDensity.current) { 56.dp.toPx() }
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 3.dp),
        horizontalArrangement = if (line.mine) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Bottom,
    ) {
        if (!line.mine) { Avatar(line.name, 28.dp); Spacer(Modifier.width(8.dp)) }
        // The reply the drag would name, shown behind the bubble as it moves.
        val hint = (kotlin.math.abs(dragX.value) / reach).coerceIn(0f, 1f)
        if (onReply != null && hint > 0.01f) {
            Icon(
                ImageVector.vectorResource(AppIcons.KeyboardArrowLeft), null,
                Modifier.padding(end = 6.dp).graphicsLayer {
                    alpha = hint
                    translationX = if (line.mine) 0f else -reach * 0.1f
                },
                tint = MaterialTheme.colorScheme.primary,
            )
        }
        Column(
            Modifier
                .widthIn(max = 290.dp)
                .graphicsLayer { translationX = dragX.value }
                .pointerInput(line.id) {
                    if (onReply != null) detectHorizontalDragGestures(
                        onHorizontalDrag = { change, amount ->
                            change.consume()
                            val bound = if (line.mine) -reach else reach
                            scope.launch { dragX.snapTo((dragX.value + amount).coerceIn(if (line.mine) bound else 0f, if (line.mine) 0f else bound)) }
                        },
                        onDragEnd = {
                            scope.launch {
                                if (kotlin.math.abs(dragX.value) > reach * 0.5f) onReply?.invoke(line)
                                dragX.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 600f))
                            }
                        },
                    )
                }
                .combinedClickable(
                    onClick = {},
                    onLongClick = { haptics.tick(); menu = true },
                )
                .background(
                    if (line.mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                    AppShapes.large,
                )
                .padding(horizontal = 14.dp, vertical = 9.dp),
        ) {
            if (!line.mine) Text(line.name, style = MaterialTheme.typography.labelMedium, color = avatarColor(line.name))
            // What this line answers: its author and a breath of it, before
            // whatever this line is itself.
            line.reply?.let { quoted ->
                Row(
                    Modifier.fillMaxWidth().clip(AppShapes.small)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (line.mine) 0.5f else 1f), AppShapes.small)
                        .padding(start = 8.dp, end = 8.dp, top = 5.dp, bottom = 5.dp),
                ) {
                    Box(Modifier.width(3.dp).height(30.dp).clip(CircleShape).background(avatarColor(quoted.name)))
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(quoted.name, style = MaterialTheme.typography.labelMedium, color = avatarColor(quoted.name), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            quoted.text, style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
            var enlarged by remember { mutableStateOf<ByteArray?>(null) }
            enlarged?.let { bytes -> StickerEnlarged(bytes) { enlarged = null } }
            val clip = line.voice
            val gif = line.gif
            val stickerBytes = remember(line.sticker) { Stickers.sent(line.sticker) }
            when {
                clip != null -> VoiceBubble(clip)
                stickerBytes != null -> StickerArt(stickerBytes, Modifier.size(128.dp)) { enlarged = stickerBytes }
                gif != null -> GifImage(gif, Modifier.size(150.dp))
                else -> if (line.text.isNotEmpty()) Text(line.text, style = MaterialTheme.typography.bodyLarge)
            }
            // The emoji this line wears, as they arrived: one chip per kind,
            // its own tap taking this phone's off or putting it on.
            r.reactions[line.id]?.takeIf { it.isNotEmpty() }?.let { worn ->
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.padding(top = 4.dp)) {
                    worn.forEach { reaction ->
                        val people = reaction.by.split(", ")
                        Row(
                            Modifier
                                .clip(CircleShape)
                                .background(
                                    if (reaction.mine) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    else MaterialTheme.colorScheme.surfaceContainerHighest,
                                    CircleShape,
                                )
                                .combinedClickable(
                                    onClick = { Together.react(line.id, reaction.emoji) },
                                    onLongClick = { com.opentune.data.Pills.info(people.joinToString(", "), context) },
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(reaction.emoji, style = MaterialTheme.typography.labelMedium)
                            if (people.size > 1) {
                                Spacer(Modifier.width(3.dp))
                                Text("${people.size}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
            // The time, and — on this phone's own lines — where each one is:
            // a clock while no relay has taken it, a check once one has, two
            // once a phone holds it, and two in the accent once it's been
            // read. Not one tick more is shown than is true.
            Row(Modifier.align(Alignment.End), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    time,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
                if (line.mine && line.id.isNotEmpty()) {
                    when {
                        line.id in r.sendingIds -> {
                            Spacer(Modifier.width(4.dp))
                            Icon(ImageVector.vectorResource(AppIcons.Schedule), "Sending", Modifier.size(13.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
                        }
                        line.id in r.seenIds -> Tick("✓✓", MaterialTheme.colorScheme.primary)
                        line.id in r.ackedIds -> Tick("✓✓", MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
                        else -> Tick("✓", MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f))
                    }
                }
            }
        }
    }
    if (menu) {
        BubbleMenu(
            line, r,
            onDismiss = { menu = false },
            onReact = { emoji -> Together.react(line.id, emoji); menu = false },
            onReply = { onReply?.invoke(line); menu = false },
            onCopy = {
                val text = line.text.ifBlank { line.preview() }
                val cm = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("chat", text))
                com.opentune.data.Pills.info(com.opentune.i18n.Tr.t("Copied"), context)
                menu = false
            },
        )
    }
}

/** The emoji a long-pressed line can be given, the ones chats keep handy. */
private val REACTIONS = listOf("❤️", "😂", "😮", "😢", "🙏", "👍")

/**
 * A chat bubble held down: the emoji the line can wear (this phone's own
 * already on it, bright), and answering or copying it — WhatsApp's own
 * menu, in this app's glass. Tapping away from it closes it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BubbleMenu(
    line: Together.ChatLine,
    r: Together.Room,
    onDismiss: () -> Unit,
    onReact: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
) {
    val mine = r.reactions[line.id].orEmpty().filter { it.mine }
    androidx.compose.ui.window.Popup(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.PopupProperties(focusable = true),
        alignment = Alignment.Center,
    ) {
        Column(
            Modifier
                .clip(AppShapes.large)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .border(1.dp, MaterialTheme.colorScheme.surfaceContainerHighest, AppShapes.large)
                .padding(horizontal = 4.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row {
                REACTIONS.forEach { emoji ->
                    Box(
                        Modifier
                            .padding(horizontal = 2.dp)
                            .clip(CircleShape)
                            .background(
                                if (mine.any { it.emoji == emoji }) MaterialTheme.colorScheme.primary.copy(alpha = 0.18f) else androidx.compose.ui.graphics.Color.Transparent,
                                CircleShape,
                            )
                            .combinedClickable(onClick = { onReact(emoji) }, onLongClick = {})
                            .padding(8.dp),
                    ) { Text(emoji, style = MaterialTheme.typography.titleMedium) }
                }
            }
            Row(Modifier.padding(top = 2.dp)) {
                androidx.compose.material3.TextButton(onClick = onReply, enabled = line.id.isNotEmpty()) {
                    Icon(ImageVector.vectorResource(AppIcons.KeyboardArrowLeft), null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(com.opentune.i18n.Tr.t("Reply"))
                }
                androidx.compose.material3.TextButton(onClick = onCopy) {
                    Icon(ImageVector.vectorResource(AppIcons.ContentCopy), null, Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(com.opentune.i18n.Tr.t("Copy"))
                }
            }
        }
    }
}

/** A tick as a message wears it (see [ChatBubble]). */
@Composable
private fun Tick(marks: String, color: Color) {
    Spacer(Modifier.width(4.dp))
    Text(marks, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = color)
}

/** A voice note or a piece of talk: play or stop, and how long it is. */
@Composable
private fun VoiceBubble(clip: Together.VoiceClip) {
    val playing by Together.playingClip.collectAsState()
    val isPlaying = playing == clip.id
    Row(verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { Together.playClip(clip) }, enabled = clip.cfg != null && clip.frames.isNotEmpty()) {
            Icon(if (isPlaying) ImageVector.vectorResource(AppIcons.Stop) else ImageVector.vectorResource(AppIcons.PlayArrow), if (isPlaying) "Stop" else "Play")
        }
        Column {
            Text(
                when {
                    clip.live && !clip.complete -> "Talking…"
                    clip.live -> "Talk"
                    else -> "Voice note"
                },
                style = MaterialTheme.typography.bodyLarge,
            )
            val sec = clip.ms / 1000
            Text("%d:%02d".format(sec / 60, sec % 60), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
