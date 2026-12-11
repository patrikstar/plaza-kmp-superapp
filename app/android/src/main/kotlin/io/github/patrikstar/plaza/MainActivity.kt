package io.github.patrikstar.plaza

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import io.github.patrikstar.plaza.app.catalog.CatalogScreen
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme

/**
 * Temporary entry point: shows the shared component catalog (same screen as the iOS-Compose app).
 * Replaced by the app shell (app/shell) once navigation exists.
 */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate(): applies postSplashScreenTheme and hooks the splash exit.
        // Later (session restore): splashScreen.setKeepOnScreenCondition { !ready } to hold it while loading.
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            PlazaTheme {
                CatalogScreen()
            }
        }
    }
}
