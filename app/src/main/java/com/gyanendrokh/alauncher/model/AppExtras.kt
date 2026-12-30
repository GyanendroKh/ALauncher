package com.gyanendrokh.alauncher.model

import androidx.compose.ui.graphics.ImageBitmap

/** What an app offers in its menu, besides the things that can be done with every app. */
class AppExtras(
    val shortcuts: List<AppShortcut> = emptyList(),
    val hasStorePage: Boolean = false
)

/** Something specific an app can open, such as a new tab in a browser. */
class AppShortcut(val id: String, val label: String, val icon: ImageBitmap?)
