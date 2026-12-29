package com.gyanendrokh.alauncher.ui.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.dimensionResource
import com.gyanendrokh.alauncher.R
import com.gyanendrokh.alauncher.data.IconLoader
import com.gyanendrokh.alauncher.model.AppEntity

/** Null in previews and tests, where icons are left blank. */
val LocalIconLoader = staticCompositionLocalOf<IconLoader?> { null }

@Composable
fun AppIcon(app: AppEntity, modifier: Modifier = Modifier, contentDescription: String? = null) {
    val loader = LocalIconLoader.current
    val icon by produceState(initialValue = loader?.cached(app), app, loader) {
        value = loader?.load(app)
    }

    val sizeModifier = modifier.size(dimensionResource(R.dimen.app_icon_size))

    when (val bitmap = icon) {
        null -> Spacer(modifier = sizeModifier)
        else -> Image(
            bitmap = bitmap,
            contentDescription = contentDescription,
            modifier = sizeModifier
        )
    }
}
