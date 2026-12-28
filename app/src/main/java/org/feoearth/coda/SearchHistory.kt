// SPDX-License-Identifier: AGPL-3.0-or-later
package org.feoearth.coda

import android.content.Context
import org.json.JSONArray

/**
 * Coda-Plus search history (iOS parity): at most 20 entries, newest first,
 * case-insensitive de-duplication, single delete and clear-all.
 */
internal const val SEARCH_HISTORY_LIMIT = 20

internal fun mergeSearchHistory(history: List<String>, query: String): List<String> {
    val keyword = query.trim()
    if (keyword.isEmpty()) return history
    return (listOf(keyword) + history.filterNot { it.equals(keyword, ignoreCase = true) })
        .take(SEARCH_HISTORY_LIMIT)
}

internal class SearchHistoryStore(context: Context) {
    private val preferences =
        context.getSharedPreferences("coda-plus-search", Context.MODE_PRIVATE)

    fun load(): List<String> = runCatching {
        val rows = JSONArray(preferences.getString(KEY, "[]"))
        List(rows.length()) { rows.getString(it) }.filter { it.isNotBlank() }
            .take(SEARCH_HISTORY_LIMIT)
    }.getOrDefault(emptyList())

    fun record(query: String): List<String> = save(mergeSearchHistory(load(), query))

    fun remove(query: String): List<String> =
        save(load().filterNot { it.equals(query, ignoreCase = true) })

    fun clear(): List<String> = save(emptyList())

    private fun save(history: List<String>): List<String> {
        preferences.edit().putString(KEY, JSONArray(history).toString()).apply()
        return history
    }

    private companion object {
        const val KEY = "history"
    }
}
