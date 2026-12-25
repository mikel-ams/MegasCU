package com.ams.megascu.data.ussd

import kotlin.math.roundToLong

/** Experimental formats: only persist explicitly available resources. */
internal object CorporateResponseParser {
    private val number = """[0-9]+(?:[.,][0-9]+)?"""
    private val amount = """($number)\s*(MB|GB)\b"""
    private val unavailable = Regex("""\b(?:consumid[oa]s?|utilizad[oa]s?|asignad[oa]s?|contratad[oa]s?|cuota|total)\b""", RegexOption.IGNORE_CASE)
    private val error = Regex("""\b(?:error|servicio no disponible|solicitud inv[aá]lida|c[oó]digo inv[aá]lido|men[uú]|seleccione|opci[oó]n)\b""", RegexOption.IGNORE_CASE)
    private fun rx(pattern: String) = Regex(pattern, RegexOption.IGNORE_CASE)
    private fun decimal(value: String) = value.replace(',', '.').toDoubleOrNull()?.takeIf { it.isFinite() && it >= 0 }

    private fun days(clause: String): Int? =
        rx("""\b(\d+)\s*d[ií]as?\b""").find(clause)?.groupValues?.get(1)?.toIntOrNull()

    fun parse(response: String): ParsedPlanData {
        if (response.isBlank() || error.containsMatchIn(response)) return ParsedPlanData()
        var result = ParsedPlanData()
        // Split on clause boundaries but retain decimal separators, including decimal commas.
        val clauses = response.split(Regex("""[;\n\r]+|(?<!\d)\.(?!\d)|\.(?=\s|$)|,(?=\s)|\s+y\s+(?=\d+(?:[.,]\d+)?\s*(?:MB|GB)\b[^;\r\n]*\b(?:LTE|4G|bonos?|datos)\b)""", RegexOption.IGNORE_CASE))
        for (raw in clauses) {
            val clause = raw.trim()
            // "available X of Y" is X; neither assigned nor consumed amounts are balances.
            val available = clause.replace(rx("""\s+(?:de|/)\s+$number\s*(?:MB|GB)\b.*$"""), "")
            if (unavailable.containsMatchIn(available)) continue
            val absent = rx("""\bno\s+(?:tiene|dispone\s+de|cuenta\s+con|posee)\s+(?:ning[uú]n\s+)?(minutos?|sms|mensajes?|bonos?|datos)\b""").find(clause)
            if (absent != null) {
                result = when (absent.groupValues[1].lowercase()) {
                    "minuto", "minutos" -> result.copy(minutesStr = "0")
                    "sms", "mensaje", "mensajes" -> result.copy(sms = 0)
                    "bono", "bonos" -> result.copy(bonusMb = 0)
                    else -> result.copy(dataMb = 0)
                }
                continue
            }
            val money = rx("""\b(?:saldo(?:\s+(?:monetario|disponible|principal|actual))?|CUP)\s*(?:es\s+de\s+)?[:=]?\s*($number)\s*CUP\b""").find(available)
            if (money != null) result = result.copy(balanceCup = decimal(money.groupValues[1]))
            val min = rx("""\bminutos?\s*(?:disponibles?|restantes?)?\s*[:=]\s*(\d{1,4}(?::[0-5]\d)?)(?![\d:])""").find(available)
                ?: rx("""\b(\d{1,4}(?::[0-5]\d)?)\s*(?:minutos?|mins?|min)\b""").find(available)
            if (min != null) result = result.copy(minutesStr = min.groupValues[1], minutesDays = if (rx(amount).containsMatchIn(available)) null else days(clause))
            val sms = rx("""\b(?:sms|mensajes?)\s*(?:disponibles?|restantes?)?\s*[:=]\s*(\d{1,5})(?!\d)""").find(available)
                ?: rx("""\b(\d{1,5})\s*(?:sms|mensajes?)\b""").find(available)
            if (sms != null) result = result.copy(sms = sms.groupValues[1].toIntOrNull(), smsDays = if (rx(amount).containsMatchIn(available) || min != null) null else days(clause))
            val matches = rx(amount).findAll(available).toList()
            if (matches.size != 1) continue
            val match = matches.single()
            // Reject unlabeled amounts; a menu or purchase offer is not an observation.
            if (!rx("""\b(?:datos|saldo|disponibles?|restantes?|paquete|bonos?|lte|4g|tiene)\b""").containsMatchIn(available)) continue
            val magnitude = decimal(match.groupValues[1]) ?: continue
            val mb = (magnitude * if (match.groupValues[2].equals("GB", true)) 1024 else 1).takeIf { it.isFinite() && it <= Long.MAX_VALUE.toDouble() }?.roundToLong() ?: continue
            val days = if (min != null || sms != null) null else days(available)
            result = when {
                rx("""\bbonos?\b""").containsMatchIn(available) -> result.copy(bonusMb = mb, bonusDays = days)
                rx("""\b(?:lte|4g)\b""").containsMatchIn(available) -> result.copy(dataLteMb = mb, dataDays = days ?: result.dataDays)
                else -> result.copy(dataMb = mb, dataDays = days ?: result.dataDays)
            }
        }
        return result
    }
}
