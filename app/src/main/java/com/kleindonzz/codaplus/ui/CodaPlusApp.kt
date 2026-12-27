package com.kleindonzz.codaplus.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kleindonzz.codaplus.data.Catalog
import com.kleindonzz.codaplus.player.PlayerViewModel
import com.kleindonzz.codaplus.ui.screens.ExploreScreen
import com.kleindonzz.codaplus.ui.screens.HomeScreen
import com.kleindonzz.codaplus.ui.screens.LibraryScreen
import com.kleindonzz.codaplus.ui.screens.MiniPlayerBar
import com.kleindonzz.codaplus.ui.screens.PlayerScreen
import com.kleindonzz.codaplus.ui.screens.PlaylistScreen
import com.kleindonzz.codaplus.ui.screens.QueueScreen

enum class TopTab(val label: String, val icon: ImageVector) {
    Home("首页", Icons.Filled.Home),
    Explore("探索", Icons.Filled.Explore),
    Library("资料库", Icons.Filled.LibraryMusic),
}

private enum class Overlay { None, Player, Queue, Playlist }

@Composable
fun CodaPlusApp(vm: PlayerViewModel = viewModel()) {
    val state by vm.state.collectAsStateWithLifecycle()
    var tab by rememberSaveable { mutableStateOf(TopTab.Home) }
    var overlay by rememberSaveable { mutableStateOf(Overlay.None) }
    var playlistId by rememberSaveable { mutableStateOf<String?>(null) }

    Scaffold(
        bottomBar = {
            Column {
                if (overlay == Overlay.None) {
                    MiniPlayerBar(state, vm, onOpenPlayer = { overlay = Overlay.Player })
                }
                NavigationBar {
                    TopTab.entries.forEach { item ->
                        NavigationBarItem(
                            selected = tab == item && overlay == Overlay.None,
                            onClick = {
                                tab = item
                                overlay = Overlay.None
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        Box(
            Modifier
                .fillMaxSize()
                .padding(padding),
        ) {
            when (overlay) {
                Overlay.Player -> PlayerScreen(
                    state, vm,
                    onClose = { overlay = Overlay.None },
                    onOpenQueue = { overlay = Overlay.Queue },
                )
                Overlay.Queue -> QueueScreen(state, vm, onBack = { overlay = Overlay.Player })
                Overlay.Playlist -> {
                    val playlist = Catalog.playlists.firstOrNull { it.id == playlistId }
                    if (playlist != null) {
                        PlaylistScreen(playlist, state, vm, onBack = { overlay = Overlay.None })
                    } else {
                        overlay = Overlay.None
                    }
                }
                Overlay.None -> when (tab) {
                    TopTab.Home -> HomeScreen(state, vm) {
                        playlistId = it.id
                        overlay = Overlay.Playlist
                    }
                    TopTab.Explore -> ExploreScreen(state, vm)
                    TopTab.Library -> LibraryScreen(state, vm) {
                        playlistId = it.id
                        overlay = Overlay.Playlist
                    }
                }
            }
        }
    }
}
