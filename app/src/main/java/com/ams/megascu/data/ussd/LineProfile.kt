package com.ams.megascu.data.ussd

import android.content.Context

internal enum class LineType(val label: String) {
    Automatic("Automática"), Personal("Personal"), Corporate("Corporativa")
}

/** Local subscription-scoped preference. No raw SIM identifiers are exported. */
internal object LineProfile {
    private fun prefs(context: Context) = context.getSharedPreferences("megas_prefs", Context.MODE_PRIVATE)
    fun type(context: Context, subscription: Int?): LineType =
        subscription?.let { id ->
            LineType.entries.firstOrNull { it.name == prefs(context).getString("line_type_$id", null) }
        } ?: LineType.Automatic

    fun set(context: Context, subscription: Int, type: LineType) {
        prefs(context).edit().putString("line_type_$subscription", type.name)
            .remove("corporate_verified_$subscription").apply()
    }

    fun corporate(context: Context, subscription: Int?): Boolean =
        type(context, subscription) == LineType.Corporate ||
            (type(context, subscription) == LineType.Automatic && verified(context, subscription))

    fun verified(context: Context, subscription: Int?): Boolean =
        subscription != null && prefs(context).getBoolean("corporate_verified_$subscription", false)

    fun automaticAllowed(context: Context, subscription: Int?): Boolean =
        !corporate(context, subscription) || verified(context, subscription)

    fun markVerified(context: Context, subscription: Int?) {
        if (subscription != null && type(context, subscription) != LineType.Personal)
            prefs(context).edit().putBoolean("corporate_verified_$subscription", true).apply()
    }

    fun codes(context: Context, subscription: Int?, requested: List<String>): List<String> =
        if (corporate(context, subscription) && requested.any(UssdReliability::isRead))
            requested.map { if (UssdReliability.isRead(it)) "*111#" else it }.distinct()
        else requested.distinct()
}
