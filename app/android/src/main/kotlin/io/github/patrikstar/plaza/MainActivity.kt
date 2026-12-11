package io.github.patrikstar.plaza

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.feature.split.ui.groups.GroupsRoute

/**
 * Single activity. Until navigation and the app shell exist, the start screen is the Split groups list
 * (the component catalog stays a module for previews and screenshot tests).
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
                GroupsRoute()
            }
        }
    }
}
