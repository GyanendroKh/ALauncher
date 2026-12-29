package com.gyanendrokh.alauncher

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.CompositionLocalProvider
import com.gyanendrokh.alauncher.navigation.Navigation
import com.gyanendrokh.alauncher.theme.LauncherTheme
import com.gyanendrokh.alauncher.ui.component.LocalIconLoader
import com.gyanendrokh.alauncher.viewmodel.AppsViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: AppsViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // The launcher is always dark, whatever the system theme is.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )

        setContent {
            LauncherTheme {
                CompositionLocalProvider(
                    LocalIconLoader provides (application as LauncherApplication).iconLoader
                ) {
                    Navigation(viewModel)
                }
            }
        }
    }

    /** The home button was pressed. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)

        viewModel.reset()
    }

    override fun onStart() {
        super.onStart()

        // Catches what the system doesn't notify about, such as labels in a new language.
        viewModel.refresh()
    }

    override fun onStop() {
        super.onStop()

        if (!isChangingConfigurations) viewModel.reset()
    }
}
