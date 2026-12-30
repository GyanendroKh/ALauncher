package com.gyanendrokh.alauncher.ui.component

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

@Composable
fun ScreenTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        modifier = modifier
            .padding(horizontal = 20.dp, vertical = 20.dp)
            .semantics { heading() },
        text = text,
        style = MaterialTheme.typography.headlineLarge
    )
}
