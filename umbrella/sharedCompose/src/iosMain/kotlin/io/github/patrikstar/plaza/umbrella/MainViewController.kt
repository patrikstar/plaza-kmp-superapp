package io.github.patrikstar.plaza.umbrella

import androidx.compose.ui.window.ComposeUIViewController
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
import platform.UIKit.UIViewController

/**
 * Entry point for the iOS-Compose app. In Swift: `MainViewControllerKt.MainViewController()`
 * (top-level Kotlin functions are exported as static methods of a `<FileName>Kt` class).
 *
 * ComposeUIViewController hosts the whole Compose UI inside one UIKit view controller;
 * SwiftUI embeds it via UIViewControllerRepresentable. It is also the ViewModelStoreOwner for `koinViewModel()`:
 * Each screen's ViewModel lives in its back stack entry's store (child of this one), see `PlazaApp`.
 * Requires `initKoin()` to have been called (app start).
 */
@Suppress("FunctionName", "unused") // Called from Swift.
fun MainViewController(): UIViewController = ComposeUIViewController {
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
    )
}
