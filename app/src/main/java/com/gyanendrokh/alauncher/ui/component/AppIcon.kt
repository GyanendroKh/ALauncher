package com.gyanendrokh.alauncher.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.Dp
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.data.IconLoader
import com.gyanendrokh.alauncher.model.AppEntity

/** Null in previews and tests, where icons are left blank. */
val LocalIconLoader = staticCompositionLocalOf<IconLoader?> { null }

/** Where an icon is, for the animation that opens the app. Only looked up when it is needed. */
class IconPosition {
    internal var coordinates: LayoutCoordinates? = null

    /** Relative to the root. Null while the icon is not on the screen. */
    val bounds: Rect?
        get() = coordinates?.takeIf { it.isAttached }?.boundsInRoot()?.takeIf { !it.isEmpty }
}

fun Modifier.trackPosition(position: IconPosition): Modifier =
    onPlaced { position.coordinates = it }

@Composable
fun AppIcon(
    app: AppEntity,
    modifier: Modifier = Modifier,
    size: Dp = dimensionResource(R.dimen.app_icon_size)
) {
    val loader = LocalIconLoader.current
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    val icon by produceState(initialValue = loader?.cached(app, sizePx), app, sizePx, loader) {
        value = loader?.load(app, sizePx)
    }

    val sizeModifier = modifier.size(size)

    when (val bitmap = icon) {
        null -> Spacer(modifier = sizeModifier)
        else -> Image(
            bitmap = bitmap,
            // It is always next to the label, or part of something that has a description.
            contentDescription = null,
            modifier = sizeModifier
        )
    }
}
