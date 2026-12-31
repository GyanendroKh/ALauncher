package com.gyanendrokh.alauncher.util

import android.app.ActivityOptions
import android.os.Build
import android.os.Bundle
import android.view.View
import android.window.SplashScreen
import androidx.compose.ui.geometry.Rect
import kotlin.math.roundToInt

/**
 * The options for starting an app that grows out of its icon, which is at [iconBounds] in this view.
 *
 * Only the system launcher may animate the windows of other apps itself. Of what is left to choose
 * from, this is the one that starts at the icon: a clip reveal is not clipped, and the icon of a
 * thumbnail animation is not drawn, at least on Android 15.
 */
fun View.launchAnimation(iconBounds: Rect): Bundle {
    // The window would be squashed if it didn't start with the proportions that it ends with.
    val startWidth = iconBounds.width
    val startHeight = startWidth * height / width.coerceAtLeast(1)

    val options = ActivityOptions.makeScaleUpAnimation(
        this,
        (iconBounds.center.x - startWidth / 2).roundToInt(),
        (iconBounds.center.y - startHeight / 2).roundToInt(),
        startWidth.roundToInt(),
        startHeight.roundToInt()
    )

    // Makes sure that the icon is also on the splash screen.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        options.splashScreenStyle = SplashScreen.SPLASH_SCREEN_STYLE_ICON
    }

    return options.toBundle()
}
