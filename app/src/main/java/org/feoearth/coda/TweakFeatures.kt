// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import android.content.SharedPreferences
import android.graphics.BitmapFactory
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

/**
 * CodaTweak 同等功能概念的安卓独立实现（不复制其代码）：
 * 自定义背景、自动播放、底栏歌词、探索按钮搜索。
 */

internal enum class AutoPlayMode(val title: String) {
    Off("关闭"), FirstEnter("首次进入"), EveryOpen("每次打开");

    companion object {
        fun fromStored(name: String?): AutoPlayMode = entries.firstOrNull { it.name == name } ?: Off
    }
}

/** 自动播放判定（纯逻辑）：首次进入=冷启动第一次到前台；每次打开=每次回前台。 */
internal fun shouldAutoPlay(mode: AutoPlayMode, firstForeground: Boolean, hasTrack: Boolean, playing: Boolean): Boolean {
    if (!hasTrack || playing) return false
    return when (mode) {
        AutoPlayMode.Off -> false
        AutoPlayMode.FirstEnter -> firstForeground
        AutoPlayMode.EveryOpen -> true
    }
}

/** 当前歌词行文本（纯逻辑）：最后一个 time<=position 的非空行。 */
internal fun currentLyricText(lines: List<LyricLine>, positionMs: Long): String? =
    lines.lastOrNull { it.time <= positionMs && it.text.isNotBlank() }?.text

internal object TweakKeys {
    const val BG_ENABLED = "custom-background-enabled"
    const val BG_OPACITY = "custom-background-opacity"
    const val BG_BLUR = "custom-background-blur"
    const val BG_VERSION = "custom-background-version"
    const val AUTO_PLAY = "auto-play-mode"
    const val DOCK_LYRIC = "dock-lyric"
    const val EXPLORE_SEARCH = "explore-button-search"
}

@Stable
internal class TweakState(private val prefs: SharedPreferences) {
    var bgEnabled by mutableStateOf(prefs.getBoolean(TweakKeys.BG_ENABLED, false)); private set
    var bgOpacity by mutableStateOf(prefs.getInt(TweakKeys.BG_OPACITY, 60)); private set
    var bgBlur by mutableStateOf(prefs.getInt(TweakKeys.BG_BLUR, 0)); private set
    var bgVersion by mutableStateOf(prefs.getLong(TweakKeys.BG_VERSION, 0)); private set
    var autoPlay by mutableStateOf(AutoPlayMode.fromStored(prefs.getString(TweakKeys.AUTO_PLAY, null))); private set
    var dockLyric by mutableStateOf(prefs.getBoolean(TweakKeys.DOCK_LYRIC, false)); private set
    var exploreSearch by mutableStateOf(prefs.getBoolean(TweakKeys.EXPLORE_SEARCH, false)); private set

    fun refresh() {
        bgEnabled = prefs.getBoolean(TweakKeys.BG_ENABLED, false)
        bgOpacity = prefs.getInt(TweakKeys.BG_OPACITY, 60)
        bgBlur = prefs.getInt(TweakKeys.BG_BLUR, 0)
        bgVersion = prefs.getLong(TweakKeys.BG_VERSION, 0)
        autoPlay = AutoPlayMode.fromStored(prefs.getString(TweakKeys.AUTO_PLAY, null))
        dockLyric = prefs.getBoolean(TweakKeys.DOCK_LYRIC, false)
        exploreSearch = prefs.getBoolean(TweakKeys.EXPLORE_SEARCH, false)
    }

    fun updateBgEnabled(v: Boolean) { prefs.edit().putBoolean(TweakKeys.BG_ENABLED, v).apply(); bgEnabled = v }
    fun updateBgOpacity(v: Int) { prefs.edit().putInt(TweakKeys.BG_OPACITY, v).apply(); bgOpacity = v }
    fun updateBgBlur(v: Int) { prefs.edit().putInt(TweakKeys.BG_BLUR, v).apply(); bgBlur = v }
    fun bumpBgVersion() { val v = System.currentTimeMillis(); prefs.edit().putLong(TweakKeys.BG_VERSION, v).apply(); bgVersion = v }
    fun updateAutoPlay(v: AutoPlayMode) { prefs.edit().putString(TweakKeys.AUTO_PLAY, v.name).apply(); autoPlay = v }
    fun updateDockLyric(v: Boolean) { prefs.edit().putBoolean(TweakKeys.DOCK_LYRIC, v).apply(); dockLyric = v }
    fun updateExploreSearch(v: Boolean) { prefs.edit().putBoolean(TweakKeys.EXPLORE_SEARCH, v).apply(); exploreSearch = v }
}

@Composable
internal fun rememberTweakState(): TweakState {
    val context = LocalContext.current.applicationContext
    val prefs = remember(context) { Library(context).preferences }
    val state = remember(prefs) { TweakState(prefs) }
    DisposableEffect(state) {
        val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> state.refresh() }
        prefs.registerOnSharedPreferenceChangeListener(listener)
        state.refresh()
        onDispose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }
    return state
}

internal fun customBackgroundFile(context: android.content.Context): File =
    File(context.filesDir, "custom-background.img")

/** 自定义背景层：铺满全屏的图片，带透明度与模糊（模糊需 Android 12+，低版本自动跳过）。 */
@Composable
internal fun CustomBackgroundLayer(state: TweakState) {
    if (!state.bgEnabled) return
    val context = LocalContext.current
    val bitmap = remember(state.bgVersion) {
        val file = customBackgroundFile(context)
        if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
    } ?: return
    var modifier = Modifier.fillMaxSize()
    if (state.bgBlur > 0 && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        modifier = modifier.blur(state.bgBlur.dp)
    }
    Image(bitmap.asImageBitmap(), null, modifier,
        contentScale = ContentScale.Crop, alpha = state.bgOpacity.coerceIn(0, 100) / 100f)
}

/** 设置区：自定义背景 / 自动播放 / 底栏歌词 / 探索按钮搜索。 */
@Composable
internal fun TweakSettingsSection() {
    val context = LocalContext.current
    val state = rememberTweakState()
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    customBackgroundFile(context).outputStream().use { input.copyTo(it) }
                }
                state.bumpBgVersion()
                state.updateBgEnabled(true)
            }
        }
    }
    SettingsSection("自定义背景") {
        SettingsToggle("启用自定义背景", state.bgEnabled, state::updateBgEnabled,
            subtitle = "在界面后显示所选图片")
        SettingsDivider()
        SettingsLine("选择背景图片", kind = SettingsRowKind.Page) { picker.launch("image/*") }
        SettingsDivider()
        Column(Modifier.padding(horizontal = 16.dp, vertical = 6.dp)) {
            Text("透明度 ${state.bgOpacity}%", fontSize = 14.sp)
            Slider(state.bgOpacity.toFloat(), { state.updateBgOpacity(it.toInt()) }, valueRange = 0f..100f)
            Text("模糊 ${state.bgBlur}dp", fontSize = 14.sp)
            Slider(state.bgBlur.toFloat(), { state.updateBgBlur(it.toInt()) }, valueRange = 0f..40f)
        }
    }
    SettingsSection("播放与底栏") {
        SettingsChoice("自动播放", state.autoPlay, AutoPlayMode.entries, AutoPlayMode::title,
            subtitle = "首次进入=冷启动时续播；每次打开=回前台续播", choose = state::updateAutoPlay)
        SettingsDivider()
        SettingsToggle("底栏歌词", state.dockLyric, state::updateDockLyric,
            subtitle = "迷你播放器第二行显示当前歌词行")
        SettingsDivider()
        SettingsToggle("探索按钮打开搜索", state.exploreSearch, state::updateExploreSearch,
            subtitle = "点探索页签时直接聚焦搜索框")
    }
}

/** 小组件当前歌词行：由底栏歌词计算时发布（应用存活期间更新）。 */
internal object WidgetLyricHolder {
    @Volatile var text: String? = null
}
