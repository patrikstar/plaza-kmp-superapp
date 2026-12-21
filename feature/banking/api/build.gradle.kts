// Banking's public surface for other mini-apps (ADR-004, ADR-029, ADR-030, ADR-031): read-only card payments, which the
// Budget imports, payments made for another mini-app with their status and a hook for completed ones, and money coming
// in from other people. Pure Kotlin.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: payments are Money with a date, sources return Flow.
            api(projects.shared.kernel)
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.datetime)
        }
    }
}
