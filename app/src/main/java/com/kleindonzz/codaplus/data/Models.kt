package com.kleindonzz.codaplus.data

/** 对应 Coda-Plus (Swift) 的歌曲/歌单模型，后续接插件源时扩展字段。 */
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val coverUrl: String? = null,
    val durationMs: Long = 0L,
    val provider: String = "",
)

data class Playlist(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val coverUrl: String? = null,
    val provider: String = "",
)

object PlaceholderData {
    val playlists = listOf(
        Playlist("daily", "每日推荐", "根据你的口味更新"),
        Playlist("liked", "我喜欢的音乐", "收藏的歌曲"),
        Playlist("recent", "最近播放", "继续听下去"),
    )
    val tracks = listOf(
        Track("1", "示例歌曲", "示例歌手", "示例专辑"),
        Track("2", "First Love", "宇多田ヒカル", "First Love"),
    )
}
