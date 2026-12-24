// What other features see of transfers (ADR-004, ADR-047): the routes of its screens and sheets, money between people as a
// chat shows it, and a hook for completed payments. Pure Kotlin.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: summaries expose Money, TransferCards returns Flow and Outcome, TransfersRoute implements Route.
            api(projects.shared.kernel)
            api(projects.core.common)
            api(projects.core.navigation)
            api(libs.kotlinx.coroutines.core)
        }
    }
}
