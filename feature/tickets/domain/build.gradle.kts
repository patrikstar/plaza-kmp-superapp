// The domain of tickets (ADR-003, ADR-056): what one can go to, the plan of its seats, and my orders.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: models expose Money, moments and Flow; the repository returns Outcome (ADR-009).
            api(projects.shared.kernel)
            api(projects.core.common)
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.datetime)
            // My cards pay for them.
            implementation(projects.feature.accounts.api)
        }
    }
}
