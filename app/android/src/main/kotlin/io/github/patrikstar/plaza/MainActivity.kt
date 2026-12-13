package io.github.patrikstar.plaza

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import io.github.patrikstar.plaza.app.shell.PlazaApp
import io.github.patrikstar.plaza.feature.split.ui.navigation.splitEntries

/**
 * Single activity. Hosts the Compose shell; the start screen comes from the Navigator (Koin, `androidAppModule`).
 * This assembler decides which features' screens exist: `splitEntries()`.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate(): applies postSplashScreenTheme and hooks the splash exit.
        // Later (session restore): splashScreen.setKeepOnScreenCondition { !ready } to hold it while loading.
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            PlazaApp(entries = { splitEntries() })
        }
    }
}
