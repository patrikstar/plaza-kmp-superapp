package io.github.patrikstar.plaza.app.graph

import io.github.patrikstar.plaza.app.database.PlazaDatabase
import io.github.patrikstar.plaza.app.database.di.plazaDatabaseModule
import io.github.patrikstar.plaza.app.demo.DemoPhotos
import io.github.patrikstar.plaza.app.demo.InAppDemoServer
import io.github.patrikstar.plaza.app.demo.LocalDemoData
import io.github.patrikstar.plaza.core.common.time.CurrentTime
import io.github.patrikstar.plaza.core.common.time.Now
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.images.ServerImages
import io.github.patrikstar.plaza.core.navigation.AppStart
import io.github.patrikstar.plaza.core.navigation.Navigator
import io.github.patrikstar.plaza.core.network.DemoServer
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.core.network.di.networkModule
import io.github.patrikstar.plaza.core.presentation.di.corePresentationModule
import io.github.patrikstar.plaza.feature.accounts.data.di.accountsDataModule
import io.github.patrikstar.plaza.feature.accounts.presentation.di.accountsPresentationModule
import io.github.patrikstar.plaza.feature.accounts.presentation.navigation.OpenBank as OpenBankAfterClosing
import io.github.patrikstar.plaza.feature.accounts.presentation.navigation.OpenTransfers
import io.github.patrikstar.plaza.feature.applock.data.di.appLockDataModule
import io.github.patrikstar.plaza.feature.applock.domain.AppLock
import io.github.patrikstar.plaza.feature.applock.domain.AppLockRepository
import io.github.patrikstar.plaza.feature.applock.domain.DeviceClock
import io.github.patrikstar.plaza.feature.applock.domain.ProtectedSession
import io.github.patrikstar.plaza.feature.applock.presentation.di.appLockPresentationModule
import io.github.patrikstar.plaza.feature.applock.presentation.navigation.AppLockRoute
import io.github.patrikstar.plaza.feature.auth.data.di.authDataModule
import io.github.patrikstar.plaza.feature.auth.domain.AuthRepository
import io.github.patrikstar.plaza.feature.auth.domain.DemoData
import io.github.patrikstar.plaza.feature.auth.domain.LocalUserData
import io.github.patrikstar.plaza.feature.auth.presentation.di.authPresentationModule
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AppEntry
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.AuthRoute
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.OpenAppSettings
import io.github.patrikstar.plaza.feature.auth.presentation.navigation.PostSignInNavigation
import io.github.patrikstar.plaza.feature.banking.presentation.di.bankingPresentationModule
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.BankingRoute
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.OpenIdentityCheck
import io.github.patrikstar.plaza.feature.banking.presentation.navigation.OpenProfile
import io.github.patrikstar.plaza.feature.budget.data.di.budgetDataModule
import io.github.patrikstar.plaza.feature.budget.domain.BudgetRepository
import io.github.patrikstar.plaza.feature.budget.presentation.di.budgetPresentationModule
import io.github.patrikstar.plaza.feature.budget.presentation.navigation.BudgetRoute
import io.github.patrikstar.plaza.feature.chat.data.di.chatDataModule
import io.github.patrikstar.plaza.feature.chat.presentation.di.chatPresentationModule
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatus
import io.github.patrikstar.plaza.feature.kyc.api.IdentityStatusSource
import io.github.patrikstar.plaza.feature.kyc.data.di.kycDataModule
import io.github.patrikstar.plaza.feature.kyc.presentation.di.kycPresentationModule
import io.github.patrikstar.plaza.feature.kyc.presentation.navigation.KycRoute
import io.github.patrikstar.plaza.feature.kyc.presentation.navigation.OpenBank
import io.github.patrikstar.plaza.feature.loans.data.di.loansDataModule
import io.github.patrikstar.plaza.feature.loans.presentation.di.loansPresentationModule
import io.github.patrikstar.plaza.feature.marketplace.data.di.marketplaceDataModule
import io.github.patrikstar.plaza.feature.marketplace.presentation.di.marketplacePresentationModule
import io.github.patrikstar.plaza.feature.profile.data.di.profileDataModule
import io.github.patrikstar.plaza.feature.profile.domain.ProfileRepository
import io.github.patrikstar.plaza.feature.profile.presentation.di.profilePresentationModule
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.IdentityState
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.ProfileIdentity
import io.github.patrikstar.plaza.feature.profile.presentation.navigation.ProfileRoute
import io.github.patrikstar.plaza.feature.rates.data.di.ratesDataModule
import io.github.patrikstar.plaza.feature.rates.presentation.di.ratesPresentationModule
import io.github.patrikstar.plaza.feature.settings.data.di.settingsDataModule
import io.github.patrikstar.plaza.feature.settings.presentation.di.settingsPresentationModule
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.AppLockState
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.CurrentProfile
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.OpenAppLock
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.OpenPasswordChange
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.ProfileKind
import io.github.patrikstar.plaza.feature.settings.presentation.navigation.SettingsRoute
import io.github.patrikstar.plaza.feature.split.api.BankPayment
import io.github.patrikstar.plaza.feature.split.api.OpenSplit
import io.github.patrikstar.plaza.feature.split.data.di.splitDataModule
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.presentation.di.splitPresentationModule
import io.github.patrikstar.plaza.feature.split.presentation.navigation.MoveExpensesToBudget
import io.github.patrikstar.plaza.feature.split.presentation.navigation.PayThroughBanking
import io.github.patrikstar.plaza.feature.split.presentation.navigation.SplitRoute
import io.github.patrikstar.plaza.feature.subscriptions.data.di.subscriptionsDataModule
import io.github.patrikstar.plaza.feature.subscriptions.presentation.di.subscriptionsPresentationModule
import io.github.patrikstar.plaza.feature.tickets.data.di.ticketsDataModule
import io.github.patrikstar.plaza.feature.tickets.presentation.di.ticketsPresentationModule
import io.github.patrikstar.plaza.feature.transfers.api.CompletedPaymentHandler
import io.github.patrikstar.plaza.feature.transfers.api.TransfersRoute
import io.github.patrikstar.plaza.feature.transfers.data.di.transfersDataModule
import io.github.patrikstar.plaza.feature.transfers.presentation.di.transfersPresentationModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * Everything except what only an assembler knows (ADR-007 Amendment 2): a new feature module goes here once. Assemblers add
 * `AppInfo`, `DemoPhotos`, `ServerAddress`, `DataStoreDirectory` and `DatabaseDirectory`.
 * The back stack starts on the intro; [AppStart] moves it to Banking before the first frame if a session is stored on the
 * device (ADR-028), and [SessionWatch] back to the intro when the session ends.
 */
public val plazaModule: Module = module {
    includes(
        corePresentationModule,
        networkModule,
        plazaDatabaseModule,
        accountsDataModule,
        accountsPresentationModule,
        appLockDataModule,
        appLockPresentationModule,
        authDataModule,
        authPresentationModule,
        bankingPresentationModule,
        budgetDataModule,
        budgetPresentationModule,
        chatDataModule,
        chatPresentationModule,
        kycDataModule,
        kycPresentationModule,
        marketplaceDataModule,
        marketplacePresentationModule,
        loansDataModule,
        loansPresentationModule,
        subscriptionsDataModule,
        subscriptionsPresentationModule,
        ticketsDataModule,
        ticketsPresentationModule,
        profileDataModule,
        profilePresentationModule,
        ratesDataModule,
        ratesPresentationModule,
        settingsDataModule,
        settingsPresentationModule,
        splitDataModule,
        splitPresentationModule,
        transfersDataModule,
        transfersPresentationModule,
    )
    // Budget, Accounts and Chat group by the user's day; the identity check needs it for ages.
    single<Today> { Today.Device }
    single<Now> { Now.Device }
    single<CurrentTime> { CurrentTime.Device }
    single<PostSignInNavigation> { create(::openAfterSignIn) }
    single<OpenProfile> { create(::openProfile) }
    single<OpenAppSettings> { create(::openAppSettings) }
    single<CurrentProfile> { create(::currentProfile) }
    single<AppLockState> { create(::appLockState) }
    single<IdentityState> { create(::identityState) }
    single<OpenAppLock> { create(::openAppLock) }
    single<OpenPasswordChange> { create(::openPasswordChange) }
    single<ProtectedSession> { create(::protectedSession) }
    single<AppLock> { create(::appLock) }
    single<ServerImages> { create(::serverImages) }
    single<LocalUserData> { create(::localUserData) }
    single<DemoServer> { create(::demoServer) }
    single<DemoData> { create(::demoData) }
    single<MoveExpensesToBudget> { create(::moveExpensesToBudget) }
    single<OpenIdentityCheck> { create(::openIdentityCheck) }
    single<OpenBank> { create(::openBank) }
    single<OpenBankAfterClosing> { create(::openBankAfterClosing) }
    single<OpenTransfers> { create(::openTransfers) }
    single<OpenSplit> { create(::openSplit) }
    single<PayThroughBanking> { create(::payThroughBanking) }
    single<CompletedPaymentHandler> { create(::settleSplitDebts) }
    single<Navigator> { create(::introFirstNavigator) }
    single<AppStart> { create(::sessionAppStart) }
    single<SessionWatch>(createdAtStart = true) { create(::sessionWatch) }
}

private fun introFirstNavigator(): Navigator = Navigator(startRoute = AuthRoute.Intro)

private fun sessionAppStart(auth: AuthRepository, appLock: AppLock, navigator: Navigator): AppStart =
    SessionAppStart(auth, appLock, navigator)

/** Never cancelled: lives as long as the app. */
private fun sessionWatch(auth: AuthRepository, profile: ProfileRepository, navigator: Navigator): SessionWatch =
    SessionWatch(auth, profile, navigator).also { watch ->
        CoroutineScope(SupervisorJob() + Dispatchers.Default).launch { watch.run() }
    }

/**
 * Sign-in leads to Banking, the main screen (ADR-041). A new account goes on to the identity check, which opens the
 * first bank account; Back leaves it for later. The offer of a PIN comes on top of either (ADR-042): the end of the last
 * session has removed the old one. A demo has nothing to protect.
 */
private fun openAfterSignIn(navigator: Navigator): PostSignInNavigation = PostSignInNavigation { entry ->
    navigator.replaceAll(
        buildList {
            add(BankingRoute.Overview)
            if (entry == AppEntry.SignUp) add(KycRoute.Status)
            if (entry != AppEntry.Demo) add(AppLockRoute.Offer)
        },
    )
}

private fun protectedSession(auth: AuthRepository, navigator: Navigator): ProtectedSession =
    AuthProtectedSession(auth, navigator)

/** Never cancelled: lives as long as the app. Does nothing until [SessionAppStart] starts it. */
private fun appLock(repository: AppLockRepository, session: ProtectedSession, clock: DeviceClock): AppLock {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    return AppLock(repository, session, clock, scope).also { lock -> scope.launch { lock.run() } }
}

/** The app lock's screen over Settings, so Back returns there. */
private fun openAppLock(navigator: Navigator): OpenAppLock =
    OpenAppLock { navigator.navigate(AppLockRoute.Settings) }

private fun openPasswordChange(navigator: Navigator): OpenPasswordChange =
    OpenPasswordChange { navigator.navigate(AuthRoute.ChangePassword) }

/** The name on the main screen is another way to the tab with the user's own page (ADR-045). */
private fun openProfile(navigator: Navigator): OpenProfile = OpenProfile { navigator.selectTab(ProfileRoute.Profile) }

/** The intro's gear opens the same Settings, but over the intro: signed out there are no tabs. */
private fun openAppSettings(navigator: Navigator): OpenAppSettings =
    OpenAppSettings { navigator.navigate(SettingsRoute.Settings) }

private fun currentProfile(auth: AuthRepository): CurrentProfile = CurrentProfile {
    auth.session.map { session ->
        when {
            session == null -> ProfileKind.None
            session.isDemo -> ProfileKind.Demo
            else -> ProfileKind.Own
        }
    }
}

/** Split's "Move to Budget" opens Budget's import over the group, so Back returns to the group (ADR-026). */
private fun moveExpensesToBudget(navigator: Navigator): MoveExpensesToBudget =
    MoveExpensesToBudget { groupId -> navigator.navigate(BudgetRoute.ImportFromSplit(groupId)) }

/** From a payment of the bank to Split, and back to the payment when Split is done (ADR-054). */
private fun openSplit(navigator: Navigator): OpenSplit = object : OpenSplit {
    override fun share(payment: BankPayment) = navigator.navigate(SplitRoute.ChooseGroup(payment))

    override fun group(groupId: String) = navigator.navigate(SplitRoute.GroupDetails(groupId))
}

/** From an account: a transfer from it, or the payment behind a line of its history. Back returns to it (ADR-047). */
private fun openTransfers(navigator: Navigator): OpenTransfers = object : OpenTransfers {
    override fun transfer(fromAccountId: String) = navigator.navigate(TransfersRoute.BetweenAccounts(fromAccountId))

    override fun payment(paymentId: String) = navigator.navigate(TransfersRoute.PaymentDetails(paymentId))
}

/** Banking has no account to show yet: the identity check opens over it, so Back returns there (ADR-037). */
private fun openIdentityCheck(navigator: Navigator): OpenIdentityCheck =
    OpenIdentityCheck { navigator.navigate(KycRoute.Status) }

/** The check is done: only the main screen is left, wherever the check was opened from. */
private fun openBank(navigator: Navigator): OpenBank =
    OpenBank { navigator.replaceAll(listOf(BankingRoute.Overview)) }

/** The account is gone, and so is everything opened from it. */
private fun openBankAfterClosing(navigator: Navigator): OpenBankAfterClosing =
    OpenBankAfterClosing { navigator.replaceAll(listOf(BankingRoute.Overview)) }

private fun payThroughBanking(navigator: Navigator): PayThroughBanking =
    SplitTransfersBridge.payThroughBanking(navigator)

private fun settleSplitDebts(groups: GroupRepository): CompletedPaymentHandler = SplitTransfersBridge.settleDebts(
    groups,
)

private fun appLockState(repository: AppLockRepository): AppLockState =
    AppLockState { repository.protection.map { it.hasPin } }

private fun identityState(source: IdentityStatusSource): IdentityState = IdentityState {
    source.status.map { status ->
        when (status) {
            IdentityStatus.Unconfirmed -> ProfileIdentity.Unconfirmed
            IdentityStatus.InReview -> ProfileIdentity.InReview
            IdentityStatus.Confirmed -> ProfileIdentity.Confirmed
        }
    }
}

/** Every mini-app's tables are in the one database (ADR-027). Theme and language are the device's, not the user's. */
private fun serverImages(server: ServerClient): ServerImages = ServerImages(server)

private fun localUserData(database: PlazaDatabase, images: ServerImages): LocalUserData = LocalUserData {
    database.clearAllTables()
    images.clear()
}

/** Never cancelled: lives as long as the app. */
private fun demoServer(photos: DemoPhotos): DemoServer =
    InAppDemoServer(CoroutineScope(SupervisorJob() + Dispatchers.Default), photos)

private fun demoData(budget: BudgetRepository, today: Today): DemoData {
    val local = LocalDemoData(budget, today)
    return DemoData { local.fill() }
}
