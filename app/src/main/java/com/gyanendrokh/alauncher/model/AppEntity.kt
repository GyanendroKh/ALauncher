package com.gyanendrokh.alauncher.model

/**
 * A launchable activity. A package can have several of them, and the same one can exist once per
 * user profile (personal and work).
 */
data class AppEntity(
    val label: String,
    val packageName: String,
    val activityName: String,
    val userSerial: Long = 0,
    val isSystemApp: Boolean = false,
    /** Changes whenever the package is updated, so that a cached icon is not reused. */
    val iconVersion: Int = 0,
    /** What the app is for, in lowercase. */
    val keywords: Set<String> = emptySet()
) {
    /** Unique among the installed apps, and stable across restarts. */
    val key: String = "$packageName/$activityName#$userSerial"
}
