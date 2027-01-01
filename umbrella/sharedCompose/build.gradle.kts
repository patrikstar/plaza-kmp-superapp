// Umbrella framework for the iOS-Compose app (ADR-004, ADR-006): links all shared Compose UI into ONE
// Kotlin framework. iOS only — Android consumes the modules directly.
// Obj-C export without SKIE: Swift only calls MainViewController().
plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    // initKoin() is a Koin entry point: the full graph is validated when this framework compiles.
    alias(libs.plugins.koin.compiler)
}

kotlin {
    listOf(iosArm64(), iosSimulatorArm64()).forEach { target ->
        target.binaries.framework {
            baseName = "SharedCompose"
            // Static: linked into the app binary at build time — faster app launch than a dynamic framework,
            // and nothing to embed separately.
            isStatic = true
        }
    }

    sourceSets {
        iosMain.dependencies {
            implementation(projects.app.demoPhotos)
            implementation(projects.app.graph)
            implementation(projects.app.shell)
            implementation(projects.core.common)
            implementation(projects.core.database)
            implementation(projects.core.datastore)
            implementation(projects.core.designsystem)
            implementation(projects.core.navigation)
            implementation(projects.core.network)
            implementation(projects.core.presentation)
            implementation(projects.feature.accounts.data)
            implementation(projects.feature.accounts.presentation)
            implementation(projects.feature.accounts.ui)
            implementation(projects.feature.applock.data)
            implementation(projects.feature.applock.domain)
            implementation(projects.feature.applock.presentation)
            implementation(projects.feature.applock.ui)
            implementation(projects.feature.auth.data)
            implementation(projects.feature.auth.presentation)
            implementation(projects.feature.auth.ui)
            implementation(projects.feature.profile.data)
            implementation(projects.feature.profile.presentation)
            implementation(projects.feature.profile.ui)
            implementation(projects.feature.banking.presentation)
            implementation(projects.feature.banking.ui)
            implementation(projects.feature.budget.data)
            implementation(projects.feature.budget.presentation)
            implementation(projects.feature.budget.ui)
            implementation(projects.feature.chat.data)
            implementation(projects.feature.chat.presentation)
            implementation(projects.feature.chat.ui)
            implementation(projects.feature.kyc.data)
            implementation(projects.feature.kyc.presentation)
            implementation(projects.feature.kyc.ui)
            implementation(projects.feature.marketplace.data)
            implementation(projects.feature.marketplace.presentation)
            implementation(projects.feature.marketplace.ui)
            implementation(projects.feature.rates.data)
            implementation(projects.feature.rates.presentation)
            implementation(projects.feature.rates.ui)
            implementation(projects.feature.settings.data)
            implementation(projects.feature.settings.presentation)
            implementation(projects.feature.settings.ui)
            implementation(projects.feature.split.data)
            implementation(projects.feature.split.presentation)
            implementation(projects.feature.split.ui)
            implementation(projects.feature.loans.data)
            implementation(projects.feature.loans.presentation)
            implementation(projects.feature.loans.ui)
            implementation(projects.feature.subscriptions.data)
            implementation(projects.feature.subscriptions.presentation)
            implementation(projects.feature.subscriptions.ui)
            implementation(projects.feature.tickets.data)
            implementation(projects.feature.tickets.presentation)
            implementation(projects.feature.tickets.ui)
            implementation(projects.feature.transfers.data)
            implementation(projects.feature.transfers.presentation)
            implementation(projects.feature.transfers.ui)
            implementation(libs.koin.core)
            implementation(libs.compose.runtime)
            implementation(libs.compose.ui)
        }
    }
}
