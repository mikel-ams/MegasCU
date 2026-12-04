package com.ams.megascu.etecsa

/** Presentation only: never replaces the freshness or download/installer trust checks. */
internal fun r193ServicesStatus(row: EtecsaRow?, nowMs: Long): String = when {
    row == null -> "Versión de referencia"
    !row.installed.known -> "Estado de instalación desconocido"
    !row.installed.present -> "No instalada"
    !r18Fresh(row.cache, nowMs) -> if (row.cache.success > 0L) "Última versión guardada" else "Versión de referencia"
    else -> row.status
}
