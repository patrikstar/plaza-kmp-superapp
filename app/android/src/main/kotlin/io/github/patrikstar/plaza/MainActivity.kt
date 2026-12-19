package io.github.patrikstar.plaza

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import io.github.patrikstar.plaza.app.shell.PlazaApp
import io.github.patrikstar.plaza.feature.auth.ui.navigation.authEntries
import io.github.patrikstar.plaza.feature.home.ui.navigation.homeEntries
import io.github.patrikstar.plaza.feature.rates.ui.navigation.ratesEntries
import io.github.patrikstar.plaza.feature.rates.ui.navigation.ratesMiniAppAppearance
import io.github.patrikstar.plaza.feature.split.ui.navigation.splitEntries
import io.github.patrikstar.plaza.feature.split.ui.navigation.splitMiniAppAppearance

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate(): applies postSplashScreenTheme and hooks the splash exit.
        installSplashScreen()
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            PlazaApp(
                entries = {
                    authEntries()
                    homeEntries(appearances = listOf(splitMiniAppAppearance, ratesMiniAppAppearance))
                    splitEntries()
                    ratesEntries()
                },
            )
        }
    }
}
