// What other features see of loans (ADR-004, ADR-055): the models, a read-only source and the routes of its screens. Pure Kotlin.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: models expose Money and dates, the source returns Flow and Outcome, LoansRoute implements Route.
            api(projects.shared.kernel)
            api(projects.core.common)
            api(projects.core.navigation)
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.datetime)
        }
    }
}
