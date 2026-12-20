// Banking's public surface for other mini-apps (ADR-004, ADR-029, ADR-030): read-only card payments, which the Budget
// imports, and the hook that reports a completed payment back to who asked for it. Pure Kotlin.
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
