package com.ams.megascu.etecsa

import android.content.SharedPreferences

internal const val R18_ETECSA_NOTICE_FRESH_MS = 900_000L

internal val EtecsaRow.r18HasUpdate: Boolean
    get() = installed.known && installed.present && verified && comparison == -1

internal fun r18Fresh(cache: EtecsaCache, nowMs: Long): Boolean =
    cache.success > 0L && cache.error == null && nowMs - cache.success in 0L..R18_ETECSA_NOTICE_FRESH_MS

internal fun EtecsaRow.r18FreshUpdate(nowMs: Long): Boolean = r18HasUpdate && r18Fresh(cache, nowMs)

/** The native notification receipt is intentionally not consulted by this UI policy. */
internal fun r18ShouldPresent(row: EtecsaRow, previous: String?, nowMs: Long): Boolean =
    row.alerts && row.r18FreshUpdate(nowMs) &&
        (previous == null || (compareEtecsaVersions(previous, row.cache.release.version) ?: -1) < 0)

internal fun r18NextEtecsaNotice(rows: List<EtecsaRow>, lastShown: (String) -> String?, nowMs: Long): EtecsaRow? =
    rows.firstOrNull { r18ShouldPresent(it, lastShown(it.app.id), nowMs) }

internal object R18EtecsaNoticeState {
    private fun key(id: String) = "r18_etecsa_modal_shown_$id"

    fun next(prefs: SharedPreferences, rows: List<EtecsaRow>, nowMs: Long = System.currentTimeMillis()): EtecsaRow? =
        r18NextEtecsaNotice(rows, { prefs.getString(key(it), null) }, nowMs)

    /** Persist only an explicit user acknowledgement of the version actually shown. */
    fun markPresented(prefs: SharedPreferences, row: EtecsaRow, nowMs: Long = System.currentTimeMillis()) {
        if (!r18ShouldPresent(row, prefs.getString(key(row.app.id), null), nowMs)) return
        prefs.edit().putString(key(row.app.id), row.cache.release.version).apply()
    }
}
