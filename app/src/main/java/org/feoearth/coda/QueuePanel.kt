// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.zIndex
import kotlin.math.abs

private val QueueShape = RoundedCornerShape(14.dp)
private val HandleWidth = 48.dp

private class QueueDrag(
    val snapshot: PlaybackQueue,
    val from: Int,
    touchY: Float,
    val grabOffset: Float,
    val rowHeight: Int,
) {
    // Only a change of destination affects the list. The lifted row reads
    // pointer movement in its graphics layer, independently of composition.
    var to by mutableIntStateOf(from)
    var touchY by mutableFloatStateOf(touchY)
    val rowTop: Float get() = touchY - grabOffset
}

/** List index of the 正在播放 label: the queue opens anchored here, with
 * the history above it revealed by scrolling back up. */
internal fun queueCurrentLabelIndex(historyCount: Int, hasCurrent: Boolean): Int =
    if (!hasCurrent) 0 else if (historyCount > 0) historyCount + 1 else 0

/** List index of the first upcoming row (after its 即将播放 label). */
internal fun queueUpcomingStartIndex(historyCount: Int, hasCurrent: Boolean): Int {
    val before = (if (historyCount > 0) historyCount + 1 else 0) + if (hasCurrent) 2 else 0
    return before + 1
}

@Composable
internal fun PhoneQueue(
    queue: PlaybackQueue, controls: PlaybackQueueControls, playing: Boolean, sync: DeviceSync,
    historyRows: List<QueueHistoryEntry>,
    onPlayHistory: (QueueHistoryEntry) -> Unit,
    onRemoveHistory: (QueueHistoryEntry) -> Unit,
    model: CodaModel? = null,
    onOpenCover: () -> Unit = {},
) {
    val upcomingCount = (queue.slots.size - queue.currentIndex - 1).coerceAtLeast(0)
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
            Text("待播清单", fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Bold)
            Text(
                if (historyRows.isNotEmpty()) "历史 ${historyRows.size} 首 · 待播 $upcomingCount 首"
                else "$upcomingCount 首歌曲",
                color = Color.White.copy(.66f), fontSize = 13.sp, lineHeight = 17.sp,
            )
        }
        Box(Modifier.weight(1f)) {
            QueuePanel(queue, controls, sync, historyRows, onPlayHistory, onRemoveHistory, playing)
        }
        if (model != null) QueuePlaybackCapsule(model, onOpenCover)
    }
}

/**
 * 待播清单底部播放胶囊：进入队列页时自下往上弹出。
 * 点按摘要回封面页；播放/暂停与下一首直接走现有播放动作。
 */
@Composable
private fun QueuePlaybackCapsule(model: CodaModel, onOpenCover: () -> Unit) {
    val track = model.current
    val reduced = LocalReducedMotion.current
    // 初始为隐藏再切到显示，确保进入队列页时入场动画真的播放（AnimatedVisibility 首次组合不播 enter）。
    val capsuleState = remember { MutableTransitionState(false) }
    var shownTrack by remember { mutableStateOf(track) }
    LaunchedEffect(track) {
        if (track != null) shownTrack = track
        capsuleState.targetState = track != null
    }
    AnimatedVisibility(
        visibleState = capsuleState,
        enter = if (reduced) fadeIn(tween(120)) else
            slideInVertically(tween(320, easing = CodaEaseOut)) { it } +
                expandVertically(tween(320, easing = CodaEaseOut), expandFrom = Alignment.Bottom) +
                fadeIn(tween(220, easing = CodaEaseOut)),
        exit = if (reduced) fadeOut(tween(120)) else
            slideOutVertically(tween(240, easing = CodaEaseInOut)) { it } +
                shrinkVertically(tween(240, easing = CodaEaseInOut), shrinkTowards = Alignment.Bottom) +
                fadeOut(tween(160)),
    ) {
        shownTrack?.let { track ->
            FloatingGlassSurface(Modifier.fillMaxWidth().padding(top = 8.dp), sampleSurface = true) {
                Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Row(Modifier.weight(1f).clickable(role = androidx.compose.ui.semantics.Role.Button,
                        onClickLabel = "回到播放页", onClick = onOpenCover)
                        .padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
                        Artwork(track, Modifier.size(40.dp), radius = 8.dp, pixels = 128, continuous = true)
                        Column(Modifier.weight(1f).padding(start = 10.dp, end = 4.dp)) {
                            Text(track.title, fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(track.artist.ifBlank { "Coda" }, fontSize = 12.sp, lineHeight = 15.sp,
                                color = LocalContentColor.current.copy(alpha = .62f),
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        PlayingIndicator(model.playing, Modifier.padding(end = 4.dp))
                    }
                    IconButton(onClick = model::togglePlay, modifier = Modifier.size(42.dp)) {
                        TransportGlyph(model.playbackRequested, null, 24.dp, LocalContentColor.current, 20.dp, 2.dp)
                    }
                    IconButton(onClick = model::next, modifier = Modifier.size(42.dp)) {
                        Icon(PlayerIcons.Next, "下一首", Modifier.size(24.dp), tint = LocalContentColor.current)
                    }
                }
            }
        }
    }
}

/** One continuous list: cross-playlist history above, the current song,
 * then the upcoming songs. It opens anchored at the current song (no
 * scroll animation) and never scrolls itself when playback advances —
 * the listener's place in the list is theirs. */
@Composable
internal fun QueuePanel(
    queue: PlaybackQueue, controls: PlaybackQueueControls, sync: DeviceSync,
    historyRows: List<QueueHistoryEntry> = emptyList(),
    onPlayHistory: (QueueHistoryEntry) -> Unit = {},
    onRemoveHistory: (QueueHistoryEntry) -> Unit = {},
    playing: Boolean = false,
) {
    val currentIndex = queue.currentIndex
    val current = queue.slots.getOrNull(currentIndex)
    val upcomingBase = if (currentIndex >= 0) currentIndex + 1 else 0
    val upcoming = remember(queue) { queue.slots.drop(upcomingBase) }
    val upcomingQueue = remember(queue) { PlaybackQueue(queue.generation, upcoming, queue.currentId) }
    val upcomingStart = queueUpcomingStartIndex(historyRows.size, current != null)

    // Anchored once, when the panel opens. Track changes must not drag the
    // list along, so nothing scrolls this state afterwards.
    val list = remember { LazyListState(queueCurrentLabelIndex(historyRows.size, current != null)) }

    val latestQueue by rememberUpdatedState(queue)
    val latestUpcomingStart by rememberUpdatedState(upcomingStart)
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val edge = with(LocalDensity.current) { 56.dp.toPx() }
    var drag by remember { mutableStateOf<QueueDrag?>(null) }
    val active = drag?.takeIf { it.snapshot.generation == queue.generation && it.snapshot.currentId == queue.currentId }
    val rows = remember(upcomingQueue, active?.from, active?.to) {
        if (active == null) upcoming else upcomingQueue.preview(active.from, active.to)
    }

    fun targetUpcoming(gesture: QueueDrag): Int {
        val layout = list.layoutInfo
        val center = gesture.rowTop + gesture.rowHeight / 2f + layout.viewportStartOffset
        val visible = layout.visibleItemsInfo
        val destination = visible.firstOrNull { center >= it.offset && center < it.offset + it.size }?.index
            ?: if (center < (visible.firstOrNull()?.offset ?: 0)) visible.firstOrNull()?.index ?: 0
            else visible.lastOrNull()?.index ?: 0
        // History and the current song can never become a reorder destination.
        return (destination - latestUpcomingStart).coerceIn(0, (upcoming.size - 1).coerceAtLeast(0))
    }

    fun commitMove(from: Int, to: Int) {
        // Advancing playback changes section boundaries without changing queue generation.
        queue.move(upcomingBase + from, upcomingBase + to)
            ?.copy(expectedCurrent = queue.currentId)?.let(controls::move)
    }
    fun keepViewport() = list.requestScrollToItem(list.firstVisibleItemIndex, list.firstVisibleItemScrollOffset)

    fun preview(gesture: QueueDrag) {
        val destination = targetUpcoming(gesture)
        if (destination != gesture.to) {
            // Keep the viewport anchored to its position as row keys move.
            keepViewport()
            gesture.to = destination
        }
        drag = gesture
    }

    LaunchedEffect(active != null, queue.generation, edge) {
        if (active == null) return@LaunchedEffect
        var lastFrame = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val elapsed = ((now - lastFrame) / 1_000_000_000f).coerceIn(0f, .05f)
            lastFrame = now
            val gesture = drag ?: break
            val height = list.layoutInfo.viewportSize.height
            val band = minOf(edge, height / 3f)
            if (band <= 0f) continue
            val top = ((band - gesture.touchY) / band).coerceIn(0f, 1f)
            val bottom = ((gesture.touchY - (height - band)) / band).coerceIn(0f, 1f)
            val step = (bottom - top) * band * 12f * elapsed
            if (step != 0f && list.scrollBy(step) != 0f) {
                drag?.let(::preview)
            }
        }
    }

    Box(Modifier.fillMaxSize().clipToBounds().pointerInput(rtl, queue.currentId) {
        if (size.width < HandleWidth.toPx()) return@pointerInput
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val snapshot = latestQueue
            val distanceFromEnd = if (rtl) down.position.x else size.width - down.position.x
            val base = if (snapshot.currentIndex >= 0) snapshot.currentIndex + 1 else 0
            val section = PlaybackQueue(snapshot.generation, snapshot.slots.drop(base), snapshot.currentId)
            if (section.slots.size < 2 || distanceFromEnd > HandleWidth.toPx()) return@awaitEachGesture
            val layout = list.layoutInfo
            val startY = down.position.y + layout.viewportStartOffset
            val row = layout.visibleItemsInfo.firstOrNull { startY >= it.offset && startY < it.offset + it.size }
                ?: return@awaitEachGesture
            val from = row.index - latestUpcomingStart
            if (from !in section.slots.indices) return@awaitEachGesture
            val gesture = QueueDrag(section, from, down.position.y, startY - row.offset, row.size)
            try {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Initial)
                    val touch = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (touch.isConsumed || event.changes.count { it.pressed } > 1 ||
                        latestQueue.generation != snapshot.generation || latestQueue.currentId != snapshot.currentId) break
                    if (!touch.pressed) {
                        drag?.let { finished ->
                            touch.consume()
                            finished.touchY = touch.position.y
                            val destination = targetUpcoming(finished)
                            if (destination != finished.from) {
                                keepViewport()
                                commitMove(finished.from, destination)
                            }
                        }
                        break
                    }
                    val delta = touch.position - down.position
                    if (drag == null && abs(delta.x) > viewConfiguration.touchSlop && abs(delta.x) > abs(delta.y)) break
                    if (drag == null && abs(delta.y) <= viewConfiguration.touchSlop) continue
                    touch.consume()
                    gesture.touchY = touch.position.y
                    preview(gesture)
                }
            } finally {
                drag = null
            }
        }
    }) {
        LazyColumn(
            Modifier.fillMaxSize(), state = list,
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            if (historyRows.isNotEmpty()) {
                item(key = "label:history") { QueueSectionLabel("历史播放") }
                itemsIndexed(historyRows, key = { _, entry -> "history:${entry.identity}" }) { _, entry ->
                    val menu = rememberCodaMenuState()
                    QueueRow(entry.track, current = false,
                        Modifier.codaPlacement(this).alpha(.62f),
                        moving = active != null, canReorder = false,
                        onPlay = { onPlayHistory(entry) },
                        onLongClick = { if (active == null) menu.open() },
                        actions = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box {
                                    IconButton(onClick = { menu.open() }, enabled = active == null) {
                                        Icon(PlayerIcons.More, "历史歌曲操作")
                                    }
                                    CodaMenu(menu, "历史歌曲操作", anchorVisible = active == null, width = 178.dp) {
                                        CodaMenuItem("播放", icon = PlayerIcons.Play) {
                                            menu.dismiss()
                                            onPlayHistory(entry)
                                        }
                                        CodaMenuDivider()
                                        CodaMenuItem("从历史移除", icon = Icons.Default.Close, destructive = true) {
                                            menu.dismiss()
                                            onRemoveHistory(entry)
                                        }
                                    }
                                }
                                Spacer(Modifier.width(HandleWidth))
                            }
                        },
                    )
                }
            }
            if (current != null) {
                item(key = "label:current") { QueueSectionLabel("正在播放") }
                item(key = "current:${current.id}") {
                    val menu = rememberCodaMenuState()
                    QueueRow(current.track, current = true,
                        Modifier.codaPlacement(this),
                        moving = active != null, canReorder = false,
                        onPlay = {},
                        onLongClick = { if (active == null) menu.open() },
                        actions = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                PlayingIndicator(playing, tint = Color.White)
                                Box {
                                    IconButton(onClick = { menu.open() }, enabled = active == null) {
                                        Icon(PlayerIcons.More, "正在播放的歌曲操作")
                                    }
                                    CodaMenu(menu, "正在播放的歌曲操作", anchorVisible = active == null, width = 178.dp) {
                                        CodaMenuItem("移出队列", icon = Icons.Default.Close, destructive = true) {
                                            menu.dismiss()
                                            controls.remove(current.id)
                                        }
                                    }
                                }
                                Spacer(Modifier.width(HandleWidth))
                            }
                        },
                    )
                }
            }
            if (rows.isNotEmpty()) {
                item(key = "label:upcoming") { QueueSectionLabel("即将播放") }
                itemsIndexed(rows, key = { _, slot -> "upcoming:${slot.id}" }) { index, slot ->
                    val picked = active?.snapshot?.slots?.get(active.from)?.id == slot.id
                    val menu = rememberCodaMenuState()
                    QueueRow(slot.track, current = false,
                        Modifier.codaPlacement(this)
                            .then(if (picked) Modifier.alpha(0f).clearAndSetSemantics {} else Modifier),
                        moving = active != null, canReorder = true,
                        onPlay = { controls.select(slot.id) },
                        onLongClick = { if (active == null) menu.open() },
                        actions = {
                            Box {
                                IconButton(onClick = { menu.open() }, enabled = active == null) {
                                    Icon(PlayerIcons.More, "待播操作")
                                }
                                CodaMenu(menu, "待播操作", anchorVisible = active == null, width = 178.dp) {
                                    val next = queue.nextMove(slot.id)
                                    CodaMenuItem("下一首播放", icon = PlayerIcons.Next, enabled = next != null) {
                                        menu.dismiss()
                                        next?.let(controls::move)
                                    }
                                    CodaMenuItem("上移", icon = Icons.Default.KeyboardArrowUp, enabled = index > 0) {
                                        menu.dismiss()
                                        commitMove(index, index - 1)
                                    }
                                    CodaMenuItem("下移", icon = Icons.Default.KeyboardArrowDown, enabled = index < rows.lastIndex) {
                                        menu.dismiss()
                                        commitMove(index, index + 1)
                                    }
                                    CodaMenuDivider()
                                    CodaMenuItem("移出队列", icon = Icons.Default.Close, destructive = true) {
                                        menu.dismiss()
                                        controls.remove(slot.id)
                                    }
                                }
                            }
                        },
                    )
                }
            } else {
                item(key = "empty") {
                    Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                        Text(if (current != null) "没有待播歌曲" else "播放队列是空的")
                    }
                }
            }
            playbackHandoffList(sync)
        }
        if (active != null) {
            val slot = active.snapshot.slots[active.from]
            QueueRow(slot.track, current = false,
                Modifier.zIndex(1f).graphicsLayer { translationY = active.rowTop }
                    .shadow(5.dp, QueueShape).clearAndSetSemantics {},
                moving = true, canReorder = true, onPlay = {},
                actions = { Spacer(Modifier.width(48.dp)) }, lifted = true)
        }
    }
}

@Composable
private fun QueueSectionLabel(text: String) {
    Text(text, Modifier.padding(start = 4.dp, top = 10.dp, bottom = 2.dp),
        fontSize = 13.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold,
        color = Color.White.copy(.45f))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun QueueRow(
    track: Track,
    current: Boolean,
    modifier: Modifier,
    moving: Boolean,
    canReorder: Boolean,
    onPlay: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    actions: @Composable () -> Unit,
    lifted: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    val background = when {
        lifted -> colors.surfaceContainerHigh
        current -> colors.surfaceVariant
        else -> Color.Transparent
    }
    Row(
        modifier.fillMaxWidth().clip(QueueShape).background(background).heightIn(min = 48.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            Modifier.weight(1f).then(
                if (onLongClick != null) Modifier.combinedClickable(
                    enabled = !moving, onClick = onPlay, onLongClick = onLongClick)
                else Modifier.clickable(enabled = !moving, onClick = onPlay))
                .padding(start = 4.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Artwork(track, Modifier.size(40.dp), radius = 5.dp, pixels = 128)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(track.title, fontSize = 16.sp, lineHeight = 21.sp, fontWeight = FontWeight.Medium,
                    maxLines = 1, overflow = TextOverflow.Ellipsis)
                val artist = track.artist.ifBlank { track.album }
                if (artist.isNotBlank()) Text(artist, fontSize = 13.sp, lineHeight = 18.sp,
                    color = LocalContentColor.current.copy(alpha = .66f), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        actions()
        if (canReorder) Box(Modifier.width(HandleWidth).height(48.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Menu, "拖动排序", Modifier.size(20.dp), tint = colors.onSurfaceVariant)
        }
    }
}
