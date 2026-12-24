// What other features see of accounts and their cards (ADR-004, ADR-029, ADR-047): the models, read-only sources and the
// routes of its screens. Everything that needs an account builds on it. Pure Kotlin.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: models expose Money and dates, sources return Flow and Outcome, AccountsRoute implements Route.
            api(projects.shared.kernel)
            api(projects.core.common)
            api(projects.core.navigation)
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.datetime)
        }
    }
}
