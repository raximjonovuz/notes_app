package com.example.notes.util

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import org.json.JSONArray

/**
 * Persists the user's most recent search queries locally in SharedPreferences.
 */
object RecentSearchesStore {
    private const val PREFS = "smartnotes_recent_searches"
    private const val KEY_LIST = "queries_v1"
    private const val MAX_ITEMS = 8

    fun load(context: Context): List<String> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_LIST, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun add(context: Context, query: String): List<String> {
        val cleaned = query.trim()
        if (cleaned.length < 2) return load(context)
        val updated = buildList {
            add(cleaned)
            load(context)
                .filterNot { it.equals(cleaned, ignoreCase = true) }
                .take(MAX_ITEMS - 1)
                .forEach { add(it) }
        }
        save(context, updated)
        return updated
    }

    fun remove(context: Context, query: String): List<String> {
        val updated = load(context).filterNot { it.equals(query, ignoreCase = true) }
        save(context, updated)
        return updated
    }

    fun clear(context: Context): List<String> {
        save(context, emptyList())
        return emptyList()
    }

    private fun save(context: Context, items: List<String>) {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LIST, arr.toString())
            .apply()
    }
}

/**
 * Builds an [AnnotatedString] with all case-insensitive occurrences of [query]
 * highlighted using [highlightBg] and [highlightTextColor].
 */
fun highlightSearchMatches(
    text: String,
    query: String,
    highlightBg: Color,
    highlightTextColor: Color
): AnnotatedString {
    val q = query.trim()
    if (q.isEmpty() || text.isEmpty()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        var startIdx = 0
        while (startIdx < text.length) {
            val found = text.indexOf(q, startIndex = startIdx, ignoreCase = true)
            if (found < 0) break
            val end = (found + q.length).coerceAtMost(text.length)
            addStyle(
                SpanStyle(
                    background = highlightBg,
                    color = highlightTextColor,
                    fontWeight = FontWeight.SemiBold
                ),
                found,
                end
            )
            startIdx = end
        }
    }
}

/**
 * Extracts a short snippet centered around the first match of [query] in [text]
 * so long notes show the matching context in search results.
 */
fun buildMatchingSnippet(text: String, query: String, maxChars: Int = 160): String {
    val clean = text.replace(Regex("\\s+"), " ").trim()
    if (clean.isEmpty()) return ""
    val q = query.trim()
    if (q.isEmpty()) return clean.take(maxChars)
    val idx = clean.indexOf(q, ignoreCase = true)
    if (idx < 0 || idx < 45) return clean.take(maxChars)
    val start = (idx - 35).coerceAtLeast(0)
    val end = (start + maxChars).coerceAtMost(clean.length)
    val prefix = if (start > 0) "…" else ""
    val suffix = if (end < clean.length) "…" else ""
    return prefix + clean.substring(start, end) + suffix
}
