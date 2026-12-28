// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.unit.dp

private val sourceModeLabels = PlaybackSourceMode.entries.map { it.label }

@Composable
internal fun PlaybackSourcePreferenceRows(
    mode: PlaybackSourceMode, changeMode: (PlaybackSourceMode) -> Unit,
) {
    if (!RuntimeSafety.mode.extensions) {
        SettingsLine("播放来源", "本地", subtitle = "完整安全模式已暂停插件和 LX 音源")
        return
    }
    SourceModeControl(mode, changeMode)
}

@Composable
internal fun SourceModeControl(mode: PlaybackSourceMode, changeMode: (PlaybackSourceMode) -> Unit) {
    CodaSegmentedControl(sourceModeLabels, mode.ordinal, "播放来源",
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 3.dp)) { changeMode(PlaybackSourceMode.entries[it]) }
}

internal fun playbackSourceNote(mode: PlaybackSourceMode): String = when (mode) {
    PlaybackSourceMode.Automatic -> "先查已授权的平台，未达标或响应较慢时再查自定义音源。最先达到期望音质的音源用于播放。"
    PlaybackSourceMode.Official -> "仅查询平台自身提供的音源，最先达到期望音质的平台用于播放。官方指资源所属平台，不代表插件获得官方认证。"
    PlaybackSourceMode.ThirdParty -> "仅使用已启用的独立音源插件和 LX 自定义音源。"
} + "已下载和已缓存的歌曲优先从本地播放。"

internal data class PlaybackQualityStop(
    val label: String, val target: PlaybackQualityTarget, val detail: String? = null,
) {
    /** Player-page menu title (iOS parity): 最高/母带 stand alone, the rest carry their spec. */
    val menuTitle: String get() = detail?.let { "$label · $it" } ?: label
}

internal val playbackQualityStops = listOf(
    PlaybackQualityStop("标准", PlaybackQualityTarget(AudioQuality.Standard), "128 kbps"),
    PlaybackQualityStop("较高", PlaybackQualityTarget(AudioQuality.Higher), "192 kbps"),
    PlaybackQualityStop("极高", PlaybackQualityTarget(AudioQuality.Extra), "320 kbps"),
    PlaybackQualityStop("无损", PlaybackQualityTarget(AudioQuality.Lossless), "16 bit"),
    PlaybackQualityStop("Hi-Res", PlaybackQualityTarget(AudioQuality.HiRes), "24 bit 及以上"),
    PlaybackQualityStop("母带", PlaybackQualityTarget(AudioQuality.Master)),
    PlaybackQualityStop("最高", PlaybackQualityTarget(AudioQuality.Master, highest = true)),
)

/**
 * The stop a served tier highlights in the player-page menu (iOS parity):
 * 高清臻音/沉浸环绕声 highlight Hi-Res, 超清母带 highlights 母带 (never 最高,
 * which is a preference, not a served tier).
 */
internal fun AudioQuality.servedStopIndex(): Int = when (this) {
    AudioQuality.Effect, AudioQuality.Spatial -> playbackQualityStops.indexOfFirst {
        it.target.quality == AudioQuality.HiRes && !it.target.highest
    }
    else -> PlaybackQualityTarget(this).stopIndex() ?: -1
}

/** Material Icons wifi and signal_cellular_alt paths (Apache-2.0). */
private object PlaybackNetworkIcons {
    val Wifi = icon(
        "wifi",
        "M1,9L3,11C7.97,6.03 16.03,6.03 21,11L23,9C16.93,2.93 7.08,2.93 1,9Z " +
            "M9,17L12,20L15,17C13.35,15.34 10.66,15.34 9,17Z " +
            "M5,13L7,15C9.76,12.24 14.24,12.24 17,15L19,13C15.14,9.14 8.87,9.14 5,13Z",
    )
    val Cellular = icon(
        "signal_cellular_alt",
        "M17,4H20V20H17V4Z M5,14H8V20H5V14Z M11,9H14V20H11V9Z",
    )

    private fun icon(name: String, path: String): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f,
    ).addPath(
        PathParser().parsePathString(path).toNodes(),
        fill = SolidColor(Color.Black),
    ).build()
}

private val qualityStopLabels = playbackQualityStops.map { it.label }

// The exact menu also exposes tiers outside the slider. Never label those as “standard”.
internal fun PlaybackQualityTarget.stopIndex(): Int? = if (highest) playbackQualityStops.lastIndex
    else playbackQualityStops.indexOfFirst { this == it.target }.takeIf { it >= 0 }

@Composable
internal fun PlaybackQualitySection(
    settings: PlaybackPreferenceSettings,
    setSpatial: (Boolean) -> Unit,
    commit: (PlaybackNetwork, PlaybackQualityTarget, PlaybackQualityTarget) -> Unit,
) {
    val active = settings.activeNetwork.preferenceTarget
    val note = when (settings.activeNetwork) {
        PlaybackNetwork.Offline, PlaybackNetwork.Unknown -> "离线或网络未知时使用移动网络偏好。"
        PlaybackNetwork.Other -> "其他非计量网络使用 Wi-Fi 偏好。"
        else -> ""
    }
    SettingsSection("期望音质", footer = "${note}调整当前网络的音质会尝试切换正在播放的在线歌曲。" +
        "标准、较高、极高分别为 128、192、320 kbps。无损为 16 bit，Hi-Res 为 24 bit 及以上。" +
        "母带只在找不到母带时降级。最高会优先寻找 Hi-Res 或更高音质。未达标时选用找到的最好音质。") {
        PlaybackNetworkQualityRow("Wi-Fi", PlaybackNetworkIcons.Wifi, settings.wifi, active == PlaybackNetwork.Wifi) {
            commit(PlaybackNetwork.Wifi, settings.wifi, it)
        }
        SettingsDivider()
        PlaybackNetworkQualityRow("移动网络", PlaybackNetworkIcons.Cellular, settings.cellular, active == PlaybackNetwork.Cellular) {
            commit(PlaybackNetwork.Cellular, settings.cellular, it)
        }
        SettingsDivider()
        SettingsToggle("优先全景声", settings.preferSpatialAudio, setSpatial,
            subtitle = "从下一首开始，歌曲和设备支持时优先播放全景声版本")
    }
}

@Composable
private fun PlaybackNetworkQualityRow(
    title: String, icon: ImageVector, target: PlaybackQualityTarget, active: Boolean,
    commit: (PlaybackQualityTarget) -> Unit,
) {
    val menu = rememberCodaMenuState()
    var preview by remember(target) { mutableStateOf<Int?>(null) }
    val selected = preview?.let { playbackQualityStops[it].target } ?: target
    val value = if (selected.highest) selected.label else when (selected.quality) {
        AudioQuality.Higher, AudioQuality.Extra -> selected.label.substringAfter(" · ")
        AudioQuality.HiRes -> "Hi-Res"
        else -> selected.label
    }
    Box {
        SettingsLine(if (active) "当前 $title" else title, value, icon, accent = active,
            kind = SettingsRowKind.Menu) { menu.open() }
        AudioQualityMenu(menu, title, target, commit)
    }
    val index = preview ?: target.stopIndex() ?: return
    CodaSlider(
        value = index, valueRange = playbackQualityStops.indices, label = "${title}期望音质",
        stateDescription = "${selected.label}，第 ${index + 1} 档，共 ${playbackQualityStops.size} 档",
        modifier = Modifier.padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
        tickLabels = qualityStopLabels,
        onValueChange = { preview = it },
        onValueChangeFinished = {
            preview = null
            commit(playbackQualityStops[it].target)
        },
    )
}
