package com.kleindonzz.codaplus.data

/** 对应 Coda-Plus (Swift) 的歌曲/歌单模型；streamUrl 为可直接播放的音频地址。 */
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val coverUrl: String? = null,
    val durationMs: Long = 0L,
    val provider: String = "",
    val streamUrl: String = "",
)

data class Playlist(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val coverUrl: String? = null,
    val provider: String = "",
    val trackIds: List<String> = emptyList(),
)
