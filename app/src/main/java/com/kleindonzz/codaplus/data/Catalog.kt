package com.kleindonzz.codaplus.data

import android.content.Context
import org.json.JSONArray

/**
 * 内置演示曲库：插件源（网易云 / Apple / QQ）移植前，先用可公开播放的
 * SoundHelix 示例音频打通搜索、队列与播放全链路。接入插件源时只需把
 * [Catalog.tracks] 换成插件返回结果，UI 与播放层不用改。
 */
object Catalog {
    val tracks: List<Track> = (1..16).map { i ->
        Track(
            id = "soundhelix-$i",
            title = "SoundHelix Song $i",
            artist = "T. Schürger",
            album = "SoundHelix 示例",
            durationMs = 0L,
            provider = "demo",
            streamUrl = "https://www.soundhelix.com/examples/mp3/SoundHelix-Song-$i.mp3",
        )
    }

    val playlists: List<Playlist> = listOf(
        Playlist(
            id = "daily", title = "每日推荐", subtitle = "根据你的口味更新",
            trackIds = tracks.take(8).map { it.id },
        ),
        Playlist(
            id = "all", title = "全部示例歌曲", subtitle = "演示曲库",
            trackIds = tracks.map { it.id },
        ),
        Playlist(
            id = "evening", title = "晚间电台", subtitle = "放松一下",
            trackIds = tracks.drop(8).map { it.id },
        ),
    )

    fun trackById(id: String): Track? = tracks.firstOrNull { it.id == id }

    fun tracksOf(playlist: Playlist): List<Track> =
        playlist.trackIds.mapNotNull(::trackById)

    // 预计算小写索引，避免每次搜索对全库重复 lowercase 分配
    private val searchIndex: List<Pair<Track, String>> by lazy {
        tracks.map { it to "${it.title} ${it.artist} ${it.album}".lowercase() }
    }

    /** 本地搜索：标题 / 歌手 / 专辑包含匹配（大小写不敏感）。 */
    fun search(query: String, pool: List<Track> = tracks): List<Track> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        if (pool === tracks) {
            return searchIndex.filter { q in it.second }.map { it.first }
        }
        return pool.filter {
            q in it.title.lowercase() || q in it.artist.lowercase() || q in it.album.lowercase()
        }
    }

    val hotWords = listOf("SoundHelix", "Song 1", "示例", "T. Schürger")
}

/** 搜索历史纯逻辑：最新在前、大小写不敏感去重、最多 20 条（与 iOS 版一致）。 */
object SearchHistoryLogic {
    const val MAX = 20

    fun record(current: List<String>, raw: String): List<String> {
        val term = raw.trim()
        if (term.isEmpty()) return current
        return (listOf(term) + current.filterNot { it.equals(term, ignoreCase = true) })
            .take(MAX)
    }

    fun sanitize(raw: List<String>): List<String> {
        val seen = mutableSetOf<String>()
        return raw.map { it.trim() }
            .filter { it.isNotEmpty() && seen.add(it.lowercase()) }
            .take(MAX)
    }
}

class SearchHistoryStore(context: Context) {
    private val prefs = context.getSharedPreferences("explore", Context.MODE_PRIVATE)

    fun load(): List<String> {
        val json = prefs.getString(KEY, null) ?: return emptyList()
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return SearchHistoryLogic.sanitize(List(arr.length()) { arr.optString(it) })
    }

    fun record(term: String): List<String> = save(SearchHistoryLogic.record(load(), term))

    fun remove(term: String): List<String> =
        save(load().filterNot { it.equals(term, ignoreCase = true) })

    fun clear(): List<String> = save(emptyList())

    private fun save(list: List<String>): List<String> {
        prefs.edit().putString(KEY, JSONArray(list).toString()).apply()
        return list
    }

    private companion object { const val KEY = "searchHistory" }
}

/** 资料库持久化：喜欢的歌曲 id、最近播放 id（最新在前，上限 100）。 */
class LibraryStore(context: Context) {
    private val prefs = context.getSharedPreferences("library", Context.MODE_PRIVATE)

    fun likedIds(): List<String> = load(KEY_LIKED)
    fun recentIds(): List<String> = load(KEY_RECENT)

    fun toggleLiked(id: String): List<String> {
        val current = likedIds()
        val next = if (id in current) current - id else listOf(id) + current
        return save(KEY_LIKED, next)
    }

    fun recordRecent(id: String): List<String> =
        save(KEY_RECENT, (listOf(id) + recentIds().filterNot { it == id }).take(100))

    private fun load(key: String): List<String> {
        val json = prefs.getString(key, null) ?: return emptyList()
        val arr = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        return List(arr.length()) { arr.optString(it) }.filter { it.isNotEmpty() }
    }

    private fun save(key: String, list: List<String>): List<String> {
        prefs.edit().putString(key, JSONArray(list).toString()).apply()
        return list
    }

    private companion object {
        const val KEY_LIKED = "likedIds"
        const val KEY_RECENT = "recentIds"
    }
}

/** 待播清单三段划分（与 iOS 版一致）：历史 / 正在播放 / 即将播放。 */
object QueueLogic {
    data class Sections<T>(val history: List<T>, val current: T?, val upcoming: List<T>)

    fun <T> sections(items: List<T>, currentIndex: Int): Sections<T> {
        if (items.isEmpty() || currentIndex !in items.indices) {
            return Sections(emptyList(), null, items)
        }
        return Sections(
            history = items.subList(0, currentIndex),
            current = items[currentIndex],
            upcoming = items.subList(currentIndex + 1, items.size),
        )
    }
}
