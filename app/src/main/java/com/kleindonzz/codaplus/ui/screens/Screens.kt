package com.kleindonzz.codaplus.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistAdd
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.kleindonzz.codaplus.data.Catalog
import com.kleindonzz.codaplus.data.LocalMusic
import com.kleindonzz.codaplus.data.Playlist
import com.kleindonzz.codaplus.data.QueueLogic
import com.kleindonzz.codaplus.data.SearchHistoryStore
import com.kleindonzz.codaplus.data.Track
import com.kleindonzz.codaplus.player.PlayerUiState
import com.kleindonzz.codaplus.player.PlayerViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
private fun PageTitle(title: String, subtitle: String) {
    Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp)) {
        Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(subtitle, style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
fun CoverArt(track: Track?, size: Int, modifier: Modifier = Modifier) {
    Box(
        modifier
            .size(size.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        if (track?.coverUrl != null) {
            AsyncImage(
                model = track.coverUrl,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(Icons.Filled.MusicNote, contentDescription = null, Modifier.size((size / 2).dp))
        }
    }
}

@Composable
fun TrackRow(
    track: Track,
    isCurrent: Boolean = false,
    onClick: () -> Unit,
    trailing: @Composable (() -> Unit)? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverArt(track, 48)
        Column(
            Modifier
                .weight(1f)
                .padding(start = 12.dp),
        ) {
            Text(
                track.title,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.SemiBold,
                color = if (isCurrent) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                listOf(track.artist, track.album).filter { it.isNotBlank() }.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (isCurrent) {
            Icon(Icons.Filled.MusicNote, contentDescription = "正在播放", tint = MaterialTheme.colorScheme.primary)
        }
        trailing?.invoke()
    }
}

@Composable
fun HomeScreen(
    state: PlayerUiState,
    vm: PlayerViewModel,
    onOpenPlaylist: (Playlist) -> Unit,
) {
    val recent = state.recentIds.mapNotNull { Catalog.trackById(it) }
    LazyColumn(Modifier.fillMaxSize()) {
        item { PageTitle("首页", "好的音乐，没有“围墙”") }
        items(Catalog.playlists, key = { it.id }) { playlist ->
            Card(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp)
                    .clickable { onOpenPlaylist(playlist) },
            ) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LibraryMusic, contentDescription = null, Modifier.size(40.dp))
                    Column(Modifier.padding(start = 16.dp)) {
                        Text(playlist.title, fontWeight = FontWeight.SemiBold)
                        Text(playlist.subtitle, style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }
        if (recent.isNotEmpty()) {
            item {
                Text(
                    "最近播放",
                    Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            itemsIndexed(recent, key = { _, track -> track.id }) { index, track ->
                TrackRow(track, track.id == state.current?.id, onClick = { vm.playTracks(recent, index) })
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ExploreScreen(state: PlayerUiState, vm: PlayerViewModel) {
    val context = LocalContext.current
    val focusManager = LocalFocusManager.current
    val store = remember { SearchHistoryStore(context.applicationContext) }
    var query by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf("") }
    var focused by remember { mutableStateOf(false) }
    var history by remember { mutableStateOf(store.load()) }

    fun commit(term: String) {
        val t = term.trim()
        if (t.isEmpty()) return
        query = t
        submitted = t
        history = store.record(t)
        focusManager.clearFocus()
    }

    val results = remember(submitted) { Catalog.search(submitted) }
    Column(Modifier.fillMaxSize()) {
        PageTitle("探索", "搜索歌曲、歌手、专辑与歌单")
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .onFocusChanged { focused = it.isFocused },
            placeholder = { Text("搜索") },
            leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
            trailingIcon = if (query.isNotEmpty()) {
                {
                    IconButton(onClick = { query = ""; submitted = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "清空")
                    }
                }
            } else null,
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { commit(query) }),
        )
        // 搜索框获焦且未输入新词时，框下方显示搜索历史（最多 20 条，与 iOS 版一致）
        if (focused && query.isBlank()) {
            if (history.isNotEmpty()) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Filled.History, contentDescription = null, Modifier.size(18.dp))
                    Text(
                        "搜索历史",
                        Modifier
                            .weight(1f)
                            .padding(start = 6.dp),
                        fontWeight = FontWeight.SemiBold,
                    )
                    TextButton(onClick = { history = store.clear() }) { Text("清除") }
                }
                FlowRow(
                    Modifier.padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    history.forEach { term ->
                        AssistChip(
                            onClick = { commit(term) },
                            label = { Text(term, maxLines = 1) },
                            trailingIcon = {
                                Icon(
                                    Icons.Filled.Close,
                                    contentDescription = "删除这条历史",
                                    Modifier
                                        .size(16.dp)
                                        .clickable { history = store.remove(term) },
                                )
                            },
                        )
                    }
                }
            } else {
                Text(
                    "热搜",
                    Modifier.padding(start = 20.dp, top = 16.dp, bottom = 8.dp),
                    fontWeight = FontWeight.SemiBold,
                )
                FlowRow(
                    Modifier.padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Catalog.hotWords.forEach { word ->
                        AssistChip(onClick = { commit(word) }, label = { Text(word) })
                    }
                }
            }
        }
        if (submitted.isNotBlank()) {
            Spacer(Modifier.height(12.dp))
            if (results.isEmpty()) {
                Text("没有找到「$submitted」", Modifier.padding(horizontal = 20.dp))
            } else {
                LazyColumn(Modifier.fillMaxSize()) {
                    itemsIndexed(results, key = { _, track -> track.id }) { index, track ->
                        TrackRow(
                            track,
                            track.id == state.current?.id,
                            onClick = { vm.playTracks(results, index) },
                        ) {
                            IconButton(onClick = { vm.addToQueue(track) }) {
                                Icon(Icons.Filled.PlaylistAdd, contentDescription = "加入待播清单")
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryScreen(
    state: PlayerUiState,
    vm: PlayerViewModel,
    onOpenPlaylist: (Playlist) -> Unit,
) {
    val context = LocalContext.current
    val permission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var granted by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, permission) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var localTracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted = it }
    LaunchedEffect(granted) {
        if (granted) {
            localTracks = withContext(Dispatchers.IO) { LocalMusic.query(context) }
        }
    }
    val liked = state.likedIds.mapNotNull { Catalog.trackById(it) }
    val recent = state.recentIds.mapNotNull { Catalog.trackById(it) }

    LazyColumn(Modifier.fillMaxSize()) {
        item { PageTitle("资料库", "歌单、收藏与本地音乐") }
        items(Catalog.playlists, key = { it.id }) { playlist ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clickable { onOpenPlaylist(playlist) }
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.LibraryMusic, contentDescription = null, Modifier.size(44.dp))
                Column(Modifier.padding(start = 16.dp)) {
                    Text(playlist.title, fontWeight = FontWeight.SemiBold)
                    Text(
                        "${playlist.subtitle} · ${playlist.trackIds.size} 首",
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
            }
        }
        if (liked.isNotEmpty()) {
            item { SectionHeader("我喜欢的音乐") }
            itemsIndexed(liked, key = { _, track -> track.id }) { index, track ->
                TrackRow(track, track.id == state.current?.id, onClick = { vm.playTracks(liked, index) })
            }
        }
        if (recent.isNotEmpty()) {
            item { SectionHeader("最近播放") }
            itemsIndexed(recent, key = { _, track -> track.id }) { index, track ->
                TrackRow(track, track.id == state.current?.id, onClick = { vm.playTracks(recent, index) })
            }
        }
        item { SectionHeader("本地音乐") }
        if (!granted) {
            item {
                TextButton(
                    onClick = { launcher.launch(permission) },
                    modifier = Modifier.padding(horizontal = 12.dp),
                ) { Text("授权读取本地音乐") }
            }
        } else if (localTracks.isEmpty()) {
            item {
                Text(
                    "未找到本地歌曲",
                    Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        } else {
            itemsIndexed(localTracks, key = { _, track -> track.id }) { index, track ->
                TrackRow(track, track.id == state.current?.id, onClick = { vm.playTracks(localTracks, index) })
            }
        }
    }
}

@Composable
private fun SectionHeader(title: String) {
    Text(
        title,
        Modifier.padding(start = 20.dp, top = 20.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
fun PlaylistScreen(
    playlist: Playlist,
    state: PlayerUiState,
    vm: PlayerViewModel,
    onBack: () -> Unit,
) {
    val tracks = remember(playlist.id) { Catalog.tracksOf(playlist) }
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.padding(start = 8.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "返回")
            }
            Column {
                Text(playlist.title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("${playlist.subtitle} · ${tracks.size} 首", style = MaterialTheme.typography.bodySmall)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { if (tracks.isNotEmpty()) vm.playTracks(tracks, 0) }) {
                Icon(Icons.Filled.PlayArrow, contentDescription = "播放全部")
            }
        }
        LazyColumn(Modifier.fillMaxSize()) {
            itemsIndexed(tracks, key = { _, track -> track.id }) { index, track ->
                TrackRow(track, track.id == state.current?.id, onClick = { vm.playTracks(tracks, index) }) {
                    IconButton(onClick = { vm.addToQueue(track) }) {
                        Icon(Icons.Filled.PlaylistAdd, contentDescription = "加入待播清单")
                    }
                }
            }
        }
    }
}

@Composable
fun MiniPlayerBar(state: PlayerUiState, vm: PlayerViewModel, onOpenPlayer: () -> Unit) {
    val current = state.current ?: return
    Card(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .clickable { onOpenPlayer() },
    ) {
        Row(
            Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            CoverArt(current, 44)
            Column(
                Modifier
                    .weight(1f)
                    .padding(start = 12.dp),
            ) {
                Text(current.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(current.artist, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
            IconButton(onClick = { vm.togglePlayPause() }) {
                Icon(
                    if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (state.isPlaying) "暂停" else "播放",
                )
            }
            IconButton(onClick = { vm.next() }) {
                Icon(Icons.Filled.SkipNext, contentDescription = "下一首")
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    if (ms <= 0) return "0:00"
    val totalSec = ms / 1000
    return "%d:%02d".format(totalSec / 60, totalSec % 60)
}

@Composable
fun PlayerScreen(
    state: PlayerUiState,
    vm: PlayerViewModel,
    onClose: () -> Unit,
    onOpenQueue: () -> Unit,
) {
    val current = state.current
    var scrubbing by remember { mutableStateOf<Float?>(null) }
    Column(
        Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onClose) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "关闭播放器")
            }
            Spacer(Modifier.weight(1f))
            if (current != null) {
                val liked = current.id in state.likedIds
                IconButton(onClick = { vm.toggleLiked(current.id) }) {
                    Icon(
                        if (liked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (liked) "取消喜欢" else "喜欢",
                        tint = if (liked) Color.Red else MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            IconButton(onClick = onOpenQueue) {
                Icon(Icons.AutoMirrored.Filled.QueueMusic, contentDescription = "待播清单")
            }
        }
        Spacer(Modifier.height(24.dp))
        CoverArt(current, 260)
        Spacer(Modifier.height(24.dp))
        Text(
            current?.title ?: "未在播放",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(current?.artist.orEmpty(), style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(24.dp))
        val duration = state.durationMs.coerceAtLeast(1L)
        val progress = scrubbing ?: (state.positionMs.toFloat() / duration).coerceIn(0f, 1f)
        Slider(
            value = progress,
            onValueChange = { scrubbing = it },
            onValueChangeFinished = {
                scrubbing?.let { vm.seekTo((it * duration).toLong()) }
                scrubbing = null
            },
        )
        Row(Modifier.fillMaxWidth()) {
            Text(formatTime((progress * duration).toLong()), style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.weight(1f))
            Text(formatTime(state.durationMs), style = MaterialTheme.typography.bodySmall)
        }
        Spacer(Modifier.height(16.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { vm.toggleShuffle() }) {
                Icon(
                    Icons.Filled.Shuffle,
                    contentDescription = "随机播放",
                    tint = if (state.shuffle) MaterialTheme.colorScheme.primary
                    else MaterialTheme.colorScheme.onSurface,
                )
            }
            IconButton(onClick = { vm.previous() }) {
                Icon(Icons.Filled.SkipPrevious, contentDescription = "上一首", Modifier.size(36.dp))
            }
            IconButton(onClick = { vm.togglePlayPause() }) {
                Icon(
                    if (state.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                    contentDescription = if (state.isPlaying) "暂停" else "播放",
                    modifier = Modifier.size(56.dp),
                )
            }
            IconButton(onClick = { vm.next() }) {
                Icon(Icons.Filled.SkipNext, contentDescription = "下一首", Modifier.size(36.dp))
            }
            IconButton(onClick = { vm.cycleRepeat() }) {
                Icon(
                    if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Filled.RepeatOne
                    else Icons.Filled.Repeat,
                    contentDescription = "循环模式",
                    tint = if (state.repeatMode != Player.REPEAT_MODE_OFF)
                        MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                )
            }
        }
    }
}

/** 待播清单：历史 / 正在播放 / 即将播放三段（与 iOS 版一致）。 */
@Composable
fun QueueScreen(state: PlayerUiState, vm: PlayerViewModel, onBack: () -> Unit) {
    val sections = QueueLogic.sections(state.queue, state.currentIndex)
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.padding(start = 8.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "返回")
            }
            Column {
                Text("待播清单", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text(
                    "历史 ${sections.history.size} 首 · 待播 ${sections.upcoming.size} 首",
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
        if (state.queue.isEmpty()) {
            Text("队列为空，播放一首歌后这里会显示待播清单。", Modifier.padding(20.dp))
            return@Column
        }
        LazyColumn(Modifier.fillMaxSize()) {
            if (sections.history.isNotEmpty()) {
                item { SectionHeader("历史") }
                itemsIndexed(sections.history, key = { i, t -> "h-$i-${t.id}" }) { index, track ->
                    TrackRow(track, onClick = { vm.playQueueIndex(index) })
                }
            }
            sections.current?.let { current ->
                item { SectionHeader("正在播放") }
                item {
                    TrackRow(
                        current,
                        isCurrent = true,
                        onClick = { vm.playQueueIndex(state.currentIndex) },
                    )
                }
            }
            if (sections.upcoming.isNotEmpty()) {
                item { SectionHeader("即将播放") }
                itemsIndexed(sections.upcoming, key = { i, t -> "u-$i-${t.id}" }) { offset, track ->
                    val index = state.currentIndex + 1 + offset
                    TrackRow(track, onClick = { vm.playQueueIndex(index) }) {
                        IconButton(onClick = { vm.removeQueueIndex(index) }) {
                            Icon(Icons.Filled.Delete, contentDescription = "从待播清单移除")
                        }
                    }
                }
            }
        }
    }
}
