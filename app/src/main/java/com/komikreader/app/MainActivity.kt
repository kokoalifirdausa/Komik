package com.komikreader.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.komikreader.app.ui.navigation.AppNavHost
import com.komikreader.app.ui.theme.KomikReaderTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as ComicApp).container

        setContent {
            val isDarkMode by container.themePreferences.isDarkMode.collectAsStateWithLifecycle()

            KomikReaderTheme(darkTheme = isDarkMode) {
                AppNavHost(
                    repository = container.repository,
                    isDarkMode = isDarkMode,
                    onToggleDarkMode = container.themePreferences::toggleDarkMode
                )
            }
        }
    }
}
