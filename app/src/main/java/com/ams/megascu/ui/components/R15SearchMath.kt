package com.ams.megascu.ui.components

import java.text.Normalizer
import java.util.Locale

internal const val R15RecentLimit = 8
internal const val R15QueryMaxLength = 80

internal fun r15CleanQuery(value: String): String = value.trim().replace(Regex("\\s+"), " ").take(R15QueryMaxLength).trim()

private fun r15QueryKey(value: String): String = Normalizer.normalize(r15CleanQuery(value), Normalizer.Form.NFD)
    .replace(Regex("\\p{M}+"), "").lowercase(Locale.ROOT)

internal fun r15RecentQueries(previous: List<String>, query: String): List<String> {
    val cleaned = r15CleanQuery(query)
    val values = if (cleaned.isEmpty()) previous else listOf(cleaned) + previous
    return values.map(::r15CleanQuery).filter(String::isNotEmpty).distinctBy(::r15QueryKey).take(R15RecentLimit)
}

internal fun r15UnitAlpha(value: Float): Float = if (value.isFinite()) value.coerceIn(0f, 1f) else 0f
