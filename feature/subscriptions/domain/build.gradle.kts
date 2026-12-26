// The domain of subscriptions (ADR-003, ADR-052): what is paid again and again, the catalogue, and what it all adds up to.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: models expose Money, dates and Flow; the repository returns Outcome (ADR-009).
            api(projects.shared.kernel)
            api(projects.core.common)
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.datetime)
            // My cards pay for them.
            implementation(projects.feature.accounts.api)
            // The totals are in the user's currency, at today's rate.
            implementation(projects.feature.rates.api)
            implementation(projects.feature.settings.api)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
