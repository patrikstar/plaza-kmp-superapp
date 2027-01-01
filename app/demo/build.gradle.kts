// The demo (ADR-040): answers for our server inside the app, and data for the mini-apps that live only on the device.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: InAppDemoServer is a DemoServer.
            api(projects.core.network)
            // The demo speaks the server's API, so the features' data layers run as they are.
            implementation(projects.shared.contract)
            implementation(projects.feature.accounts.contract)
            implementation(projects.feature.profile.contract)
            implementation(projects.feature.chat.contract)
            implementation(projects.feature.kyc.contract)
            implementation(projects.feature.loans.contract)
            implementation(projects.feature.marketplace.contract)
            implementation(projects.feature.split.contract)
            implementation(projects.feature.subscriptions.contract)
            implementation(projects.feature.tickets.contract)
            implementation(projects.feature.transfers.contract)
            // `api`: LocalDemoData fills its repository.
            api(projects.feature.budget.domain)
            // An engine without a network. Made for tests, but it is what a server inside the app needs.
            implementation(libs.ktor.client.mock)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
