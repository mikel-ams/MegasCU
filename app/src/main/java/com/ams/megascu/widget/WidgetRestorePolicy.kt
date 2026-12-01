package com.ams.megascu.widget

internal object WidgetRestorePolicy {
    fun canUseSnapshot(currentSubscription: Int?, storedSubscription: Int?, updatedAt: Long): Boolean =
        currentSubscription != null && currentSubscription >= 0 &&
            storedSubscription == currentSubscription && updatedAt > 0L
}
