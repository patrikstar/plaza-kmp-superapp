// The app's DI graph shared by all three assemblers (ADR-007 Amendment 2): the start route and every Koin module
// a client needs, in one `plazaModule`. Pure Kotlin, so the SwiftUI umbrella can use it too. Assemblers add only
// what is platform-specific (AppInfo).
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // The app's one database: every feature's DAO comes from here (ADR-027).
            implementation(projects.app.database)
            implementation(projects.app.demo)
            implementation(projects.core.common)
            implementation(projects.core.images)
            implementation(projects.core.navigation)
            implementation(projects.core.network)
            implementation(projects.core.presentation)
            implementation(projects.feature.accounts.data)
            implementation(projects.feature.accounts.presentation)
            implementation(projects.feature.applock.data)
            // The graph gives the lock its session (Auth) and starts it (ADR-042).
            implementation(projects.feature.applock.domain)
            implementation(projects.feature.applock.presentation)
            implementation(projects.feature.auth.data)
            // SignOut is implemented here with AuthRepository (assemblers may see a feature's domain, ADR-004).
            implementation(projects.feature.auth.domain)
            implementation(projects.feature.auth.presentation)
            implementation(projects.feature.profile.data)
            implementation(projects.feature.profile.domain)
            implementation(projects.feature.profile.presentation)
            implementation(projects.feature.banking.presentation)
            implementation(projects.feature.budget.data)
            implementation(projects.feature.budget.domain)
            implementation(projects.feature.budget.presentation)
            implementation(projects.feature.chat.data)
            implementation(projects.feature.chat.presentation)
            implementation(projects.feature.kyc.api)
            implementation(projects.feature.kyc.data)
            implementation(projects.feature.kyc.presentation)
            implementation(projects.feature.marketplace.data)
            implementation(projects.feature.marketplace.presentation)
            implementation(projects.feature.rates.data)
            implementation(projects.feature.rates.presentation)
            implementation(projects.feature.settings.data)
            implementation(projects.feature.settings.presentation)
            implementation(projects.feature.split.data)
            implementation(projects.feature.split.domain)
            implementation(projects.feature.split.presentation)
            implementation(projects.feature.loans.data)
            implementation(projects.feature.loans.presentation)
            implementation(projects.feature.subscriptions.data)
            implementation(projects.feature.subscriptions.presentation)
            implementation(projects.feature.tickets.data)
            implementation(projects.feature.tickets.presentation)
            // Split pays debts through Transfers: the graph links completed payments to Split (ADR-030).
            implementation(projects.feature.transfers.api)
            implementation(projects.feature.transfers.data)
            implementation(projects.feature.transfers.presentation)
            // `api`: plazaModule is a Koin Module.
            api(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
