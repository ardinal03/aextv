package com.aex.tv.launcher

/** Lightweight metadata-only app record (zero retained Drawables/Bitmaps to minimize 1 GB STB RAM). */
data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val versionName: String,
    val versionCode: Long,
    val lastUpdateTime: Long,
    val lastOpenedTime: Long,
    val categoryLabel: String,
    val sourceLabel: String,
    val isSystemApp: Boolean,
    val isPinned: Boolean
) {
    val bannerCacheKey: String get() = "${packageName}_${versionCode}"
}
