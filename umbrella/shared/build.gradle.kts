// Umbrella framework for the native SwiftUI app (ADR-004, ADR-006, ADR-007): presentation + data + DI, NO Compose.
// Swift sees only what is exported below, enhanced by SKIE.
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    // initKoin() is a Koin entry point: the full graph is validated when this framework compiles.
    alias(libs.plugins.koin.compiler)
    alias(libs.plugins.skie)
}

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "Shared"
            isStatic = true
            // export = these modules' public API goes into the Swift header. Everything else (data, kernel internals,
            // Koin) is linked but invisible to Swift: smaller header, faster Swift compile, clean surface.
            export(projects.core.navigation)
            export(projects.core.paging)
            export(projects.core.presentation)
            export(projects.feature.accounts.api)
            export(projects.feature.accounts.presentation)
            export(projects.feature.applock.presentation)
            export(projects.feature.auth.presentation)
            export(projects.feature.banking.presentation)
            export(projects.feature.budget.presentation)
            export(projects.feature.chat.api)
            export(projects.feature.chat.presentation)
            export(projects.feature.kyc.api)
            export(projects.feature.kyc.presentation)
            export(projects.feature.loans.api)
            export(projects.feature.loans.presentation)
            export(projects.feature.marketplace.presentation)
            export(projects.feature.profile.presentation)
            export(projects.feature.rates.presentation)
            export(projects.feature.settings.api)
            export(projects.feature.settings.presentation)
            export(projects.feature.split.presentation)
            export(projects.feature.subscriptions.presentation)
            export(projects.feature.tickets.presentation)
            export(projects.feature.transfers.api)
            export(projects.feature.transfers.presentation)
        }
    }

    sourceSets {
        iosMain.dependencies {
            // `api` is required for export().
            api(projects.core.navigation)
            api(projects.core.paging)
            api(projects.core.presentation)
            api(projects.feature.accounts.api)
            api(projects.feature.accounts.presentation)
            api(projects.feature.applock.presentation)
            api(projects.feature.auth.presentation)
            api(projects.feature.banking.presentation)
            api(projects.feature.budget.presentation)
            api(projects.feature.chat.api)
            api(projects.feature.chat.presentation)
            api(projects.feature.kyc.api)
            api(projects.feature.kyc.presentation)
            api(projects.feature.loans.api)
            api(projects.feature.loans.presentation)
            api(projects.feature.marketplace.presentation)
            api(projects.feature.profile.presentation)
            api(projects.feature.rates.presentation)
            api(projects.feature.settings.api)
            api(projects.feature.settings.presentation)
            api(projects.feature.split.presentation)
            api(projects.feature.subscriptions.presentation)
            api(projects.feature.tickets.presentation)
            api(projects.feature.transfers.api)
            api(projects.feature.transfers.presentation)
            implementation(projects.app.demo)
            implementation(projects.app.graph)
            implementation(projects.core.common)
            implementation(projects.core.images)
            implementation(projects.shared.kernel)
            implementation(projects.feature.applock.data)
            implementation(projects.feature.applock.domain)
            implementation(projects.feature.auth.data)
            implementation(projects.feature.profile.data)
            implementation(projects.feature.split.data)
            implementation(projects.core.network)
            implementation(projects.feature.rates.data)
            // The graph needs a DataStoreDirectory from this assembler.
            implementation(projects.core.datastore)
            implementation(projects.feature.settings.data)
            // The graph needs a DatabaseDirectory from this assembler.
            implementation(projects.core.database)
            implementation(projects.feature.budget.data)
            implementation(projects.feature.accounts.data)
            implementation(projects.feature.transfers.data)
            implementation(projects.feature.chat.data)
            implementation(libs.koin.core)
        }
    }
}
