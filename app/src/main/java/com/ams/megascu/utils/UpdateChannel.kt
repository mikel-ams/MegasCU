package com.ams.megascu.utils

/** A stored subscription, independent of the APK's own stability. */
enum class UpdateChannel(val storedValue: String, val label: String) {
    STABLE("stable", "Estable"), BETA("beta", "Beta");

    internal fun allows(version: SemanticRelease): Boolean =
        version.pre.firstOrNull()?.lowercase() != "dev" && (version.pre.isEmpty() || this == BETA)

    companion object {
        internal fun forInstalled(version: SemanticRelease): UpdateChannel =
            if (version.pre.isEmpty() || version.pre.firstOrNull()?.lowercase() == "dev") STABLE else BETA

        fun fromPreference(value: String?, installedName: String): UpdateChannel =
            entries.firstOrNull { it.storedValue == value }
                ?: MegasReleaseContract.version(installedName)?.version?.let(::forInstalled) ?: STABLE

        fun versionLabel(name: String): String {
            val pre = MegasReleaseContract.version(name)?.version?.pre.orEmpty()
            return when (pre.firstOrNull()?.lowercase()) {
                null -> "Estable"
                "rc" -> "RC"
                "beta" -> "Beta"
                "dev" -> "DEV"
                else -> "Preliminar"
            }
        }
    }
}
