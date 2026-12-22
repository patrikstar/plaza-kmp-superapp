package io.github.patrikstar.plaza

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import io.github.patrikstar.plaza.app.shell.PlazaApp
import io.github.patrikstar.plaza.core.navigation.AppStart
import io.github.patrikstar.plaza.feature.auth.ui.navigation.authEntries
import io.github.patrikstar.plaza.feature.banking.ui.navigation.bankingEntries
import io.github.patrikstar.plaza.feature.banking.ui.navigation.bankingMiniAppAppearance
import io.github.patrikstar.plaza.feature.budget.ui.navigation.budgetEntries
import io.github.patrikstar.plaza.feature.budget.ui.navigation.budgetMiniAppAppearance
import io.github.patrikstar.plaza.feature.chat.ui.navigation.chatEntries
import io.github.patrikstar.plaza.feature.chat.ui.navigation.chatMiniAppAppearance
import io.github.patrikstar.plaza.feature.home.ui.navigation.homeEntries
import io.github.patrikstar.plaza.feature.kyc.ui.navigation.kycEntries
import io.github.patrikstar.plaza.feature.kyc.ui.navigation.kycMiniAppAppearance
import io.github.patrikstar.plaza.feature.rates.ui.navigation.ratesEntries
import io.github.patrikstar.plaza.feature.rates.ui.navigation.ratesMiniAppAppearance
import io.github.patrikstar.plaza.feature.settings.ui.navigation.settingsEntries
import io.github.patrikstar.plaza.feature.split.ui.navigation.splitEntries
import io.github.patrikstar.plaza.feature.split.ui.navigation.splitMiniAppAppearance
import org.koin.android.ext.android.inject

class MainActivity : ComponentActivity() {
    private val appStart: AppStart by inject()

    /**
     * The theme chosen in Settings can differ from the device's: the system bar icons follow the drawn theme, or
     * they would be dark on a dark app bar.
     */
    private fun matchSystemBarsTo(isDark: Boolean) {
        val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { isDark }
        enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Must run before super.onCreate(): applies postSplashScreenTheme and hooks the splash exit. The splash stays
        // until the first screen is chosen from the stored session (ADR-028), so sign-in never flashes before Home.
        installSplashScreen().setKeepOnScreenCondition { !appStart.isReady.value }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            PlazaApp(
                entries = {
                    authEntries()
                    homeEntries(
                        appearances = listOf(
                            splitMiniAppAppearance,
                            ratesMiniAppAppearance,
                            budgetMiniAppAppearance,
                            bankingMiniAppAppearance,
                            chatMiniAppAppearance,
                            kycMiniAppAppearance,
                        ),
                    )
                    settingsEntries()
                    splitEntries()
                    ratesEntries()
                    budgetEntries()
                    bankingEntries()
                    chatEntries()
                    kycEntries()
                },
                onDarkThemeChanged = ::matchSystemBarsTo,
            )
        }
    }
}
