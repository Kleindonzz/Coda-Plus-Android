// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import android.content.SharedPreferences
import android.os.SystemClock
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runInterruptible
import kotlinx.coroutines.withTimeoutOrNull

/** 相似推荐续播开关（默认开，与 iOS `settings.similarAutoPlay` 对齐）。 */
internal object SimilarAutoPlaySetting {
    const val KEY = "similar-auto-play"

    fun enabled(preferences: SharedPreferences): Boolean = preferences.getBoolean(KEY, true)

    fun set(preferences: SharedPreferences, enabled: Boolean) {
        preferences.edit().putBoolean(KEY, enabled).apply()
    }
}

/** 一次续播判断所需的全部条件，抽成纯数据以便单测。 */
internal data class SimilarRefillContext(
    val enabled: Boolean,
    val playWhenReady: Boolean,
    val hasNext: Boolean,
    val repeat: QueueRepeat,
    val radio: Boolean,
    val listeningFeed: Boolean,
    val offline: Boolean,
    val online: Boolean,
    val supported: Boolean,
)

/**
 * 与 iOS `refillSimilarIfNeeded` 对齐：仅当队列没有下一首时续播；电台/FM 与
 * 场景推荐流本身无尽、循环模式自带下一首、离线队列不联网补歌，均不触发。
 * 安卓额外要求 playWhenReady，避免冷启动恢复到队尾暂停时擅自联网追加。
 */
internal fun similarRefillEligible(context: SimilarRefillContext): Boolean =
    context.enabled && context.playWhenReady && !context.hasNext &&
        context.repeat == QueueRepeat.Off && !context.radio && !context.listeningFeed &&
        !context.offline && context.online && context.supported

/** 排除种子与队列已有歌曲、去重后最多追加 20 首（iOS 拉 30 首取前 20 新歌）。 */
internal fun similarRefillBatch(
    fetched: List<Track>, queuedIds: Set<String>, seedId: String, limit: Int = 20,
): List<Track> {
    val seen = HashSet(queuedIds).apply { add(seedId) }
    return fetched.filter { seen.add(it.id) }.take(limit)
}

/** 同一队列位置最多尝试 2 次（iOS 按种子歌曲计数；安卓按 slot，换队列重播同歌可再试）。 */
internal class SimilarRefillAttempts(private val max: Int = 2) {
    private var slotId: String? = null
    private var count = 0

    fun tryAcquire(slot: String): Boolean {
        if (slot != slotId) {
            slotId = slot
            count = 0
        }
        if (count >= max) return false
        count++
        return true
    }

    fun reset() {
        slotId = null
        count = 0
    }
}

/**
 * 队尾自动续播：最后一首开始播放时提前拉相似歌曲追加到队尾（随机序尾部，
 * 见 PlaybackShuffleOrder 的插入语义）；若拉取未赶在播完前落地，队列已结束时
 * `PlaybackQueueController.extend` 会跳到新尾部继续播。复用手动「相似歌曲」
 * 同一插件 API（catalog@1 getSimilarSongs）。
 */
@UnstableApi
internal class SimilarAutoPlayRefill(
    private val enabled: () -> Boolean,
    private val online: () -> Boolean,
    private val listeningFeedActive: () -> Boolean,
    private val fetch: suspend (Track) -> List<Track> = ::fetchSimilarSongs,
) {
    private var job: Job? = null
    private var seedSlotId: String? = null
    private var retryAt = 0L
    private val attempts = SimilarRefillAttempts()

    fun invalidate() {
        job?.cancel()
        job = null
        seedSlotId = null
        retryAt = 0L
        attempts.reset()
    }

    fun update(scope: CoroutineScope, player: Player, queue: PlaybackQueueController) {
        val snapshot = queue.snapshot()
        val slot = snapshot.slots.getOrNull(snapshot.currentIndex)
        if (slot == null) return
        if (seedSlotId != null && seedSlotId != slot.id) {
            // 用户已切走：旧拉取作废，让新队尾能立即触发。
            job?.cancel()
            job = null
            seedSlotId = null
            retryAt = 0L
        }
        if (job?.isActive == true || SystemClock.elapsedRealtime() < retryAt) return
        val track = slot.track
        val provider = track.playbackProvider
        val context = SimilarRefillContext(
            enabled = enabled(),
            playWhenReady = player.playWhenReady,
            hasNext = snapshot.currentIndex < snapshot.slots.lastIndex,
            repeat = when (player.repeatMode) {
                Player.REPEAT_MODE_ALL -> QueueRepeat.All
                Player.REPEAT_MODE_ONE -> QueueRepeat.One
                else -> QueueRepeat.Off
            },
            radio = slot.radio != null,
            listeningFeed = listeningFeedActive(),
            offline = slot.offlineScope != null || slot.intent == PlaybackIntent.Download ||
                track.localUri != null,
            online = online(),
            supported = provider != null &&
                provider.scriptPlatform()?.has("catalog@1", "getSimilarSongs") == true,
        )
        if (!similarRefillEligible(context)) return
        if (!attempts.tryAcquire(slot.id)) return
        seedSlotId = slot.id
        val queueSize = snapshot.slots.size
        job = scope.launch {
            val fetched = withTimeoutOrNull(10_000) {
                try {
                    fetch(track)
                } catch (cancelled: kotlinx.coroutines.CancellationException) {
                    throw cancelled
                } catch (_: Exception) {
                    null
                }
            }
            if (seedSlotId != slot.id) return@launch
            seedSlotId = null
            // 拉取期间用户切歌、自己加歌、关开关或改循环：按用户留下的队列为准，不追加。
            val now = queue.snapshot()
            val stillTail = now.currentId == slot.id && now.slots.size == queueSize &&
                now.currentIndex == now.slots.lastIndex
            if (!enabled() || !stillTail || player.repeatMode != Player.REPEAT_MODE_OFF) return@launch
            val batch = similarRefillBatch(
                fetched.orEmpty(), now.slots.mapTo(hashSetOf()) { it.track.id }, track.id,
            )
            if (batch.isEmpty() || !queue.extend(slot.id, batch)) {
                // 失败或无新歌：退避后由播放心跳重试，次数由 attempts 上限兜底。
                retryAt = SystemClock.elapsedRealtime() + 10_000
                return@launch
            }
            attempts.reset()
            retryAt = 0L
        }
    }
}

private suspend fun fetchSimilarSongs(seed: Track): List<Track> = runInterruptible(Dispatchers.IO) {
    val adapter = seed.playbackProvider?.scriptPlatform() ?: unsupportedPlatform()
    adapter.call("catalog@1", "getSimilarSongs", seed.scriptSong(), 30)
        .checkedScriptRows().scriptTracks(adapter.provider)
}
