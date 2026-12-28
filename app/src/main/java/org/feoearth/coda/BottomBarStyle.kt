// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import android.content.SharedPreferences
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.keyframes
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.platform.LocalContext

/**
 * 底栏样式三选一。概念参考 iOS 社区常见的三种底栏风格
 * （原始 / 滚动收缩 / Safari 风格），安卓端独立实现。
 */
internal enum class BottomBarStyle(val title: String) {
    Original("原始版本"),
    Shrinking("滚动收缩"),
    Safari("Safari 风格");

    companion object {
        fun fromStored(name: String?): BottomBarStyle =
            entries.firstOrNull { it.name == name } ?: Original
    }
}

private const val BOTTOM_BAR_STYLE = "bottom-bar-style"

@Stable
internal class BottomBarStyleChoice(private val prefs: SharedPreferences) {
    var selection by mutableStateOf(BottomBarStyle.fromStored(prefs.getString(BOTTOM_BAR_STYLE, null)))
        private set

    fun select(value: BottomBarStyle) {
        prefs.edit().putString(BOTTOM_BAR_STYLE, value.name).apply()
        selection = value
        DockScrollState.expand()
    }

    fun refresh() {
        selection = BottomBarStyle.fromStored(prefs.getString(BOTTOM_BAR_STYLE, null))
    }
}

/** 读当前底栏样式并监听偏好变化，设置里改动后底栏实时生效。 */
@Composable
internal fun rememberBottomBarStyle(): BottomBarStyleChoice {
    val context = LocalContext.current.applicationContext
    val prefs = remember(context) { Library(context).preferences }
    val choice = remember(prefs) { BottomBarStyleChoice(prefs) }
    DisposableEffect(choice) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == BOTTOM_BAR_STYLE || key == null) choice.refresh()
        }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        choice.refresh()
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return choice
}

/**
 * 滚动收缩判定（纯逻辑，可单测）：内容下滑（deltaY<0，手指上滑）累积超过阈值收缩；
 * 内容上滑（deltaY>0）累积超过阈值展开；方向反转时累积清零，避免抖动。
 */
internal class DockShrinkLogic(private val threshold: Float = 90f) {
    var shrunk: Boolean = false
        private set
    private var accumulated = 0f

    fun onScroll(deltaY: Float): Boolean {
        if (deltaY == 0f) return shrunk
        if ((deltaY < 0) != (accumulated < 0)) accumulated = 0f
        accumulated += deltaY
        when {
            !shrunk && accumulated <= -threshold -> { shrunk = true; accumulated = 0f }
            shrunk && accumulated >= threshold -> { shrunk = false; accumulated = 0f }
        }
        return shrunk
    }

    fun expand() { shrunk = false; accumulated = 0f }
}

/** 滚动收缩的全局状态：内容区 nested scroll 喂入，底栏读取。 */
internal object DockScrollState {
    private val logic = DockShrinkLogic()
    var shrunk by mutableStateOf(false)
        private set

    fun onScroll(deltaY: Float) { shrunk = logic.onScroll(deltaY) }
    fun expand() { logic.expand(); shrunk = false }
}

/** 只观察不消费的 nested scroll 连接，挂在内容区外层即可感知列表滚动方向。 */
internal fun dockShrinkNestedScroll(enabled: () -> Boolean): NestedScrollConnection =
    object : NestedScrollConnection {
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
            if (enabled() && source == NestedScrollSource.UserInput) {
                DockScrollState.onScroll(consumed.y)
            }
            return Offset.Zero
        }
    }

/**
 * 推荐 / 音乐库 tab 点击刷新信号：底栏点击时递增对应计数，
 * 页面监听计数变化后强制刷新，底栏图标同时做一次反弹动画。
 * 只在重复点击当前 tab 时触发刷新（切换 tab 本身已有加载逻辑）。
 */
internal object TabRefreshState {
    var homeTick by mutableIntStateOf(0)
        private set
    var libraryTick by mutableIntStateOf(0)
        private set

    fun tick(tab: PhoneTab): Int = when (tab) {
        PhoneTab.Home -> homeTick
        PhoneTab.Library -> libraryTick
        PhoneTab.Explore -> 0
    }

    fun request(tab: PhoneTab) {
        when (tab) {
            PhoneTab.Home -> homeTick++
            PhoneTab.Library -> libraryTick++
            PhoneTab.Explore -> Unit
        }
    }
}

/** tab 图标反弹：点击刷新时先压下再弹过头回到原尺寸。 */
@Composable
internal fun Modifier.tabBounce(tab: PhoneTab): Modifier {
    val tick = TabRefreshState.tick(tab)
    val reduced = LocalReducedMotion.current
    val scale = remember { Animatable(1f) }
    LaunchedEffect(tick, reduced) {
        if (tick == 0 || reduced) return@LaunchedEffect
        scale.snapTo(1f)
        scale.animateTo(1f, keyframes {
            durationMillis = 420
            .8f at 90
            1.14f at 220
            .96f at 320
            1f at 420
        })
    }
    return graphicsLayer {
        scaleX = scale.value
        scaleY = scale.value
    }
}
