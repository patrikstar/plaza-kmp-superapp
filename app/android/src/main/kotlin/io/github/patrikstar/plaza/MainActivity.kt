package io.github.patrikstar.plaza

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import io.github.patrikstar.plaza.app.shell.PlazaApp
import io.github.patrikstar.plaza.feature.accounts.ui.navigation.accountsEntries
import io.github.patrikstar.plaza.feature.applock.ui.AppLockGate
import io.github.patrikstar.plaza.feature.applock.ui.navigation.appLockEntries
import io.github.patrikstar.plaza.feature.auth.ui.navigation.authEntries
import io.github.patrikstar.plaza.feature.banking.ui.navigation.bankingEntries
import io.github.patrikstar.plaza.feature.banking.ui.navigation.homeTabAppearance
import io.github.patrikstar.plaza.feature.budget.ui.navigation.budgetEntries
import io.github.patrikstar.plaza.feature.budget.ui.navigation.budgetMiniAppAppearance
import io.github.patrikstar.plaza.feature.chat.ui.navigation.chatEntries
import io.github.patrikstar.plaza.feature.chat.ui.navigation.chatTabAppearance
import io.github.patrikstar.plaza.feature.kyc.ui.navigation.kycEntries
import io.github.patrikstar.plaza.feature.kyc.ui.navigation.kycMiniAppAppearance
import io.github.patrikstar.plaza.feature.loans.ui.navigation.loansEntries
import io.github.patrikstar.plaza.feature.marketplace.ui.navigation.marketplaceEntries
import io.github.patrikstar.plaza.feature.marketplace.ui.navigation.marketplaceMiniAppAppearance
import io.github.patrikstar.plaza.feature.profile.ui.navigation.profileEntries
import io.github.patrikstar.plaza.feature.profile.ui.navigation.profileTabAppearance
import io.github.patrikstar.plaza.feature.rates.ui.navigation.ratesEntries
import io.github.patrikstar.plaza.feature.rates.ui.navigation.ratesMiniAppAppearance
import io.github.patrikstar.plaza.feature.settings.ui.navigation.settingsEntries
import io.github.patrikstar.plaza.feature.settings.ui.navigation.settingsTabAppearance
import io.github.patrikstar.plaza.feature.split.ui.navigation.splitEntries
import io.github.patrikstar.plaza.feature.split.ui.navigation.splitMiniAppAppearance
import io.github.patrikstar.plaza.feature.subscriptions.ui.navigation.subscriptionsEntries
import io.github.patrikstar.plaza.feature.subscriptions.ui.navigation.subscriptionsMiniAppAppearance
import io.github.patrikstar.plaza.feature.tickets.ui.navigation.ticketsEntries
import io.github.patrikstar.plaza.feature.tickets.ui.navigation.ticketsMiniAppAppearance
import io.github.patrikstar.plaza.feature.transfers.ui.navigation.transfersEntries

class MainActivity : ComponentActivity() {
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
        // until PlazaApp knows its first screen and theme (ADR-028), then goes at once: PlazaApp's own splash starts
        // with the same picture, and the default fade would make the mark blink (ADR-013 Amendment 1).
        var readyToDraw = false
        installSplashScreen().apply {
            setKeepOnScreenCondition { !readyToDraw }
            setOnExitAnimationListener { it.remove() }
        }
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent {
            PlazaApp(
                entries = {
                    authEntries()
                    appLockEntries()
                    settingsEntries()
                    splitEntries()
                    ratesEntries()
                    budgetEntries()
                    bankingEntries(
                        miniApps = listOf(
                            splitMiniAppAppearance,
                            ratesMiniAppAppearance,
                            budgetMiniAppAppearance,
                            marketplaceMiniAppAppearance,
                            subscriptionsMiniAppAppearance,
                            ticketsMiniAppAppearance,
                            kycMiniAppAppearance,
                        ),
                    )
                    accountsEntries()
                    transfersEntries()
                    chatEntries()
                    kycEntries()
                    marketplaceEntries()
                    loansEntries()
                    subscriptionsEntries()
                    ticketsEntries()
                    profileEntries()
                },
                tabs = listOf(homeTabAppearance, chatTabAppearance, profileTabAppearance, settingsTabAppearance),
                gate = { screens -> AppLockGate(screens) },
                onDarkThemeChanged = ::matchSystemBarsTo,
                onReadyToDraw = { readyToDraw = true },
            )
        }
    }
}
