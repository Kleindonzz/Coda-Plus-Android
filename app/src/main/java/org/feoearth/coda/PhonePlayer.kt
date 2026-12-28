// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import androidx.compose.ui.res.stringResource
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.zIndex
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

/** 底栏歌词：开关开启且有歌词时返回当前行，否则 null（显示歌手）。 */
@Composable
internal fun dockLyricText(model: CodaModel): String? {
    val context = androidx.compose.ui.platform.LocalContext.current
    val state = rememberTweakState()
    val track = model.current ?: return null
    if (!state.dockLyric) return null
    val lines = model.lyricsStore.forTrack(track).document?.lines.orEmpty()
    if (lines.isEmpty()) return null
    val text = currentLyricText(lines, model.clock.position + model.lyricOffset)
    if (WidgetLyricHolder.text != text) {
        WidgetLyricHolder.text = text
        MusicWidgets.changed(context)
    }
    return text
}

@Composable
internal fun PhoneDock(
    model: CodaModel, insets: WindowInsets, selected: PhoneTab,
    onTab: (PhoneTab) -> Unit, onDragTab: (PhoneTab) -> Unit,
    openPlayer: () -> Unit, shared: PlayerSharedLayout,
) {
    val style = rememberBottomBarStyle().selection
    Box(Modifier.fillMaxWidth().windowInsetsPadding(insets).padding(start = 12.dp, end = 12.dp, bottom = 6.dp),
        contentAlignment = Alignment.BottomCenter) {
        Column(Modifier.widthIn(max = if (shared.tabletDevice) Dp.Infinity else 540.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            when (style) {
                BottomBarStyle.Original -> {
                    PhoneMiniPlayer(model, shared, openPlayer)
                    FloatingGlassSurface(Modifier.fillMaxWidth(), sampleSurface = true) { DockTabs(selected, onTab, onDragTab) }
                }
                BottomBarStyle.Shrinking -> AnimatedContent(DockScrollState.shrunk, label = "Dock shrink") { shrunk ->
                    if (!shrunk) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PhoneMiniPlayer(model, shared, openPlayer)
                            FloatingGlassSurface(Modifier.fillMaxWidth(), sampleSurface = true) { DockTabs(selected, onTab, onDragTab) }
                        }
                    } else {
                        // 收缩态：左小圆圈（当前页图标，点按展开）+ 迷你播放器。
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically) {
                            DockCircleButton(selected.icon, selected.title, selected = true) { DockScrollState.expand() }
                            Box(Modifier.weight(1f)) { PhoneMiniPlayer(model, shared, openPlayer, compact = true) }
                        }
                    }
                }
                BottomBarStyle.Safari -> Row(Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    DockCircleButton(PhoneTab.Home.icon, PhoneTab.Home.title, selected = selected == PhoneTab.Home, bounce = true) {
                        // Always route through onTab so re-tapping 推荐 refreshes it.
                        onTab(PhoneTab.Home)
                    }
                    Box(Modifier.weight(1f)) {
                        SafariCapsule(model, shared, openPlayer, openExplore = { onTab(PhoneTab.Explore) })
                    }
                    DockCircleButton(PhoneTab.Library.icon, PhoneTab.Library.title, selected = selected == PhoneTab.Library, bounce = true) {
                        onTab(PhoneTab.Library)
                    }
                }
            }
        }
    }
}

/**
 * Tap bounce for the 推荐 / 音乐库 tabs: press down, then spring back with a
 * slight overshoot while the tab content refreshes.
 */
@Composable
private fun rememberTabBounce(): Pair<Modifier, () -> Unit> {
    val scale = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    val reduced = LocalReducedMotion.current
    val modifier = Modifier.graphicsLayer { scaleX = scale.value; scaleY = scale.value }
    val bounce: () -> Unit = {
        if (!reduced) scope.launch {
            scale.animateTo(.8f, tween(90))
            scale.animateTo(1f, spring(dampingRatio = .38f, stiffness = 420f))
        }
    }
    return modifier to bounce
}

@Composable
private fun DockCircleButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, selected: Boolean, bounce: Boolean = false, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val (bounceModifier, playBounce) = rememberTabBounce()
    FloatingGlassSurface(Modifier.size(52.dp), shape = CircleShape, sampleSurface = true) {
        IconButton(onClick = { if (bounce) playBounce(); onClick() }, modifier = Modifier.fillMaxSize()) {
            Icon(icon, label, Modifier.size(24.dp).then(if (bounce) bounceModifier else Modifier),
                tint = if (selected) colors.primary else colors.onSurface.copy(alpha = .8f))
        }
    }
}

/**
 * Safari 风格中间播放胶囊：封面+歌名+歌手+播放/暂停+下一首。
 * 点按进播放页；上划进探索；左滑下一首、右滑上一首。
 * 胶囊同时登记为共享封面的迷你端点：播放页下滑关闭时封面落回胶囊，
 * 不再与胶囊自带封面重叠残留。
 */
@Composable
private fun SafariCapsule(model: CodaModel, shared: PlayerSharedLayout, openPlayer: () -> Unit, openExplore: () -> Unit) {
    val track = model.current
    val density = LocalDensity.current
    FloatingGlassSurface(Modifier.fillMaxWidth().heightIn(min = 52.dp), sampleSurface = true) {
        Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp)
            .onGloballyPositioned {
                if (shared.movesCoverFromDock) {
                    shared.cover.dockViewport = it
                    val anchor = PlayerDockAnchor(Rect(it.positionInRoot(), it.size.toSize()), shared.window)
                    if (anchor.fits(shared.window)) shared.motion.dock = anchor
                }
            }
            .pointerInput(track?.id) {
                var dx = 0f; var dy = 0f
                detectDragGestures(
                    onDragStart = { dx = 0f; dy = 0f },
                    onDragEnd = {
                        val threshold = with(density) { 36.dp.toPx() }
                        when {
                            dy < -threshold && abs(dy) > abs(dx) -> openExplore()
                            dx < -threshold && abs(dx) > abs(dy) -> if (track != null) model.next()
                            dx > threshold && abs(dx) > abs(dy) -> if (track != null) model.previous()
                        }
                    },
                    onDragCancel = { dx = 0f; dy = 0f },
                ) { change, drag -> change.consume(); dx += drag.x; dy += drag.y }
            },
            verticalAlignment = Alignment.CenterVertically) {
            var menu by remember(track?.id) { mutableStateOf(false) }
            Box(Modifier.weight(1f)) {
                CompositionLocalProvider(LocalCoverEndpoint provides
                    if (track != null && shared.movesCoverFromDock)
                        CoverEndpoint(shared.cover, CoverSlot.Mini) else null) {
                    DockTrackSummary(track, track != null && model.playingPreview, openPlayer, Modifier.fillMaxWidth(),
                        shared.motion, capsule = true, compact = true, lyricText = dockLyricText(model),
                        onLongClick = if (track != null) ({ menu = true }) else null)
                }
                if (track != null) PlayerTrackMenuPopup(model, track, menu, { menu = it },
                    openDestination = LocalTrackDestination.current)
            }
            IconButton(onClick = model::togglePlay, enabled = track != null, modifier = Modifier.size(42.dp)) {
                TransportGlyph(model.playbackRequested, null, 24.dp, LocalContentColor.current, 20.dp, 2.dp)
            }
            IconButton(onClick = model::next, enabled = track != null, modifier = Modifier.size(42.dp)) {
                Icon(PlayerIcons.Next, stringResource(R.string.media_next), Modifier.size(22.dp))
            }
        }
    }
}

/** Keep the same measured slot and transition origin while Media3 restores the queue. */
@Composable
internal fun PhoneMiniPlayer(
    model: CodaModel, shared: PlayerSharedLayout, openPlayer: () -> Unit, landscape: Boolean = false, compact: Boolean = false,
) {
    val track = model.current
    val enabled = track != null
    val height = if (landscape) LandscapeChromeMetrics.barHeight else 52.dp
    val control = if (landscape || compact) 36.dp else 42.dp
    PlayerMiniSurface(shared, height, enabled, openPlayer, seekModel = model.takeIf { landscape }) {
        Row(Modifier.fillMaxWidth().heightIn(min = height)
            .padding(start = if (compact) 4.dp else 8.dp, end = if (landscape && !compact) 12.dp else 6.dp),
            verticalAlignment = Alignment.CenterVertically) {
            var menu by remember(track?.id) { mutableStateOf(false) }
            Box(Modifier.weight(1f)) {
                DockTrackSummary(track, enabled && model.playingPreview, openPlayer, Modifier.fillMaxWidth(), shared.motion,
                    capsule = true, compact = compact, lyricText = dockLyricText(model),
                    onLongClick = if (track != null) ({ menu = true }) else null)
                // Long-pressing the mini bar opens the same menu as the player
                // page, including 前往来源歌单 / 从当前歌单删除.
                if (track != null) PlayerTrackMenuPopup(model, track, menu, { menu = it },
                    openDestination = LocalTrackDestination.current)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(if (landscape && !compact) 10.dp else 0.dp)) {
                DockTransport(model, enabled, buttonSize = control, iconSize = 20.dp)
            }
        }
    }
}

@Composable
internal fun PlayerMiniSurface(
    shared: PlayerSharedLayout, minimumHeight: Dp, enabled: Boolean, openPlayer: () -> Unit,
    seekModel: CodaModel? = null, content: @Composable () -> Unit,
) {
    val motion = shared.motion
    val density = LocalDensity.current
    var measuredHeight by remember(density, minimumHeight) { mutableStateOf(minimumHeight) }
    val covered = !motion.showDock
    // Leave the actual bar's space in the scaffold even while its visual endpoint is away.
    Box(Modifier.zIndex(1f).fillMaxWidth().heightIn(min = if (covered) measuredHeight else minimumHeight)
        .openPlayerOnSwipe(enabled && !covered, shared, openPlayer)
        .onGloballyPositioned {
            if (!covered) measuredHeight = with(density) { it.size.height.toDp() }
            if (shared.hasDock) {
                val anchor = PlayerDockAnchor(Rect(it.positionInRoot(), it.size.toSize()), shared.window)
                if (anchor.fits(shared.window)) motion.dock = anchor
            }
        }) {
        if (!covered) {
            val shell = if (shared.usesSharedBounds) Modifier else Modifier.graphicsLayer {
                alpha = motion.frame.desktopDockAlpha
            }
            FloatingGlassSurface(shell.fillMaxWidth(), shape = shared.dockShape,
                materialModifier = shared.dockMaterial, sampleSurface = shared.tablet) {
                Box(Modifier.fillMaxWidth().graphicsLayer {
                    val t = motion.frame.open
                    alpha = motion.frame.miniContentAlpha
                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                    if (shared.usesSharedBounds) {
                        val offset = (shared.anchor?.topLeft ?: Offset.Zero) * -t
                        translationX = offset.x
                        translationY = offset.y
                    }
                }.onGloballyPositioned { shared.cover.dockViewport = it }) {
                    CompositionLocalProvider(LocalPlayerEndpoint provides if (enabled) PlayerEndpoint(shared, mini = true) else null,
                        LocalCoverEndpoint provides if (enabled && shared.movesCoverFromDock)
                        CoverEndpoint(shared.cover, CoverSlot.Mini) else null) {
                        if (seekModel == null) content()
                        else PlaybackProgress(seekModel, tint = LocalContentColor.current, rowHeight = minimumHeight,
                            docked = true, enabled = enabled) { content() }
                    }
                }
            }
        }
    }
}

@Composable
internal fun DockTrackSummary(
    track: Track?, preview: Boolean, openPlayer: () -> Unit, modifier: Modifier, motion: PlayerSharedMotion,
    capsule: Boolean = false, compact: Boolean = false, onLongClick: (() -> Unit)? = null,
    lyricText: String? = null,
) {
    val colors = MaterialTheme.colorScheme
    val radius = if (capsule) 6.dp else 7.dp
    val shape = if (capsule) ContinuousArtworkShape(radius) else RoundedCornerShape(radius)
    val artwork = Modifier.size(if (compact) 34.dp else 40.dp)
    val expand = when {
        track == null -> Modifier
        onLongClick != null -> Modifier.combinedClickable(
            onClickLabel = stringResource(R.string.nav_open_player),
            onLongClickLabel = "更多播放操作", onLongClick = onLongClick, onClick = openPlayer)
        else -> Modifier.clickable(onClickLabel = stringResource(R.string.nav_open_player), onClick = openPlayer)
    }
    Row(modifier.onGloballyPositioned {
        if (track == null) motion.dockSummary = null
        else if (!motion.moving) motion.dockSummary = Rect(it.positionInRoot(), it.size.toSize())
    }.then(expand)
        .padding(start = if (capsule) 4.dp else 0.dp)
        .padding(vertical = if (capsule) 6.dp else 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (track != null) PlayerCoverImage(track, artwork, radius, 128, continuous = capsule, shadow = if (capsule) 4.dp else 0.dp)
        else Box(artwork.background(colors.surfaceVariant, shape),
            contentAlignment = Alignment.Center) {
            Icon(PlayerIcons.Note, null, Modifier.size(22.dp), tint = colors.onSurfaceVariant.copy(alpha = .45f))
        }
        val ink = LocalContentColor.current
        Column(Modifier.padding(start = if (compact) 6.dp else 10.dp, end = if (capsule && !compact) 10.dp else 4.dp),
            verticalArrangement = Arrangement.spacedBy(if (capsule) 1.dp else 0.dp)) {
            Text(track?.title ?: stringResource(R.string.nav_not_playing), Modifier.playerElement(PlayerElement.Title), color = ink, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 18.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(if (preview) stringResource(R.string.nav_preview) else lyricText ?: track?.artist?.ifBlank { "Coda" } ?: "Coda",
                Modifier.playerElement(PlayerElement.Artist), fontSize = 12.sp, lineHeight = 15.sp, color = ink.copy(alpha = if (capsule) .62f else .68f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

@Composable
internal fun DockTransport(model: CodaModel, enabled: Boolean, buttonSize: Dp = 42.dp, iconSize: Dp = 23.dp, playSize: Dp = iconSize) {
    TransportButtons(model, Modifier.size(buttonSize), enabled, iconSize, playSize, compact = true)
}

@Composable
private fun Modifier.openPlayerOnSwipe(enabled: Boolean, shared: PlayerSharedLayout, openPlayer: () -> Unit): Modifier {
    val density = LocalDensity.current
    val reduced = LocalReducedMotion.current
    val window = shared.window
    val motion = shared.motion
    val travel = with(density) { 28.dp.toPx() }
    val prediction = with(density) { 72.dp.toPx() }
    // This modifier stays on the fixed dock slot, outside the transforming shell.
    return playerVerticalDrag(enabled, direction = -1, coordinateSpace = window,
        onDrag = { distance ->
            if (!reduced) motion.pull(distance, shared.anchor?.top ?: window.height * .55f)
        },
        onEnd = { distance, velocity ->
            val open = distance < 0 && (distance < -travel || distance + velocity * .25f < -prediction)
            motion.release(open, velocity, reduced)
            if (open) openPlayer()
        }, onCancel = motion::cancelPull)
}

@Composable
internal fun DockTabs(selected: PhoneTab, onTab: (PhoneTab) -> Unit, onDragTab: (PhoneTab) -> Unit) {
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val count = PhoneTab.entries.size
    val position = rememberRailPosition(selected.ordinal.toFloat(), count)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val drag = Modifier.railDrag(position, rtl, count, liveFrom = selected.ordinal) { next ->
        onDragTab(PhoneTab.entries[next])
    }
    BoxWithConstraints(Modifier.fillMaxWidth().padding(4.dp).then(drag)) {
        val cell = maxWidth / count
        CompatibleGlassSurface(Modifier.matchParentSize().wrapContentSize(Alignment.CenterStart).width(cell).fillMaxHeight()
            .offset { androidx.compose.ui.unit.IntOffset((cell.toPx() * position.value).roundToInt(), 0) }
            .padding(horizontal = 4.dp), role = GlassRole.Selection, scene = inlineGlassScene,
            dragging = { position.dragging || pressed })
        Row(Modifier.fillMaxWidth().selectableGroup()) {
            PhoneTab.entries.forEach { tab ->
                DockTab(tab, selected == tab, position.dragging, interaction, Modifier.weight(1f)) { onTab(tab) }
            }
        }
    }
}

@Composable
private fun DockTab(tab: PhoneTab, selected: Boolean, dragging: Boolean, interaction: MutableInteractionSource, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val colorAnimation = if (dragging || LocalReducedMotion.current) snap<Color>() else tween<Color>(150)
    val tint by animateColorAsState(if (selected) colors.primary else colors.onSurface.copy(alpha = .8f),
        colorAnimation, label = "Tab tint")
    val refreshTab = tab == PhoneTab.Home || tab == PhoneTab.Library
    val (bounceModifier, playBounce) = rememberTabBounce()
    Column(modifier.heightIn(min = 56.dp).clip(CircleShape)
        .selectable(selected, interactionSource = interaction, indication = null, role = Role.Tab,
            onClick = { if (refreshTab) playBounce(); onClick() }),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)) {
        Icon(tab.icon, null, Modifier.size(if (tab == PhoneTab.Library) 26.dp else 23.dp)
            .then(if (refreshTab) bounceModifier else Modifier), tint = tint)
        Text(tab.title, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 10.sp, lineHeight = 13.sp, color = tint, fontWeight = FontWeight.SemiBold)
    }
}
