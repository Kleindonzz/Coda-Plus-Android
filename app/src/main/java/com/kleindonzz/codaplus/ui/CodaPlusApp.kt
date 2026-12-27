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
import com.kleindonzz.codaplus.ui.screens.ExploreScreen
import com.kleindonzz.codaplus.ui.screens.HomeScreen
import com.kleindonzz.codaplus.ui.screens.LibraryScreen
import com.kleindonzz.codaplus.ui.screens.MiniPlayerBar
import com.kleindonzz.codaplus.ui.screens.PlayerScreen

enum class TopTab(val label: String, val icon: ImageVector) {
    Home("首页", Icons.Filled.Home),
    Explore("探索", Icons.Filled.Explore),
    Library("资料库", Icons.Filled.LibraryMusic),
}

@Composable
fun CodaPlusApp() {
    var tab by rememberSaveable { mutableStateOf(TopTab.Home) }
    var showPlayer by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        bottomBar = {
            Column {
                if (!showPlayer) {
                    MiniPlayerBar(onOpenPlayer = { showPlayer = true })
                }
                NavigationBar {
                    TopTab.entries.forEach { item ->
                        NavigationBarItem(
                            selected = tab == item && !showPlayer,
                            onClick = {
                                tab = item
                                showPlayer = false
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
            if (showPlayer) {
                PlayerScreen(onClose = { showPlayer = false })
            } else {
                when (tab) {
                    TopTab.Home -> HomeScreen()
                    TopTab.Explore -> ExploreScreen()
                    TopTab.Library -> LibraryScreen()
                }
            }
        }
    }
}
