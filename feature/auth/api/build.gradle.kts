// Auth's public surface for other features (ADR-004): who the app is talking to. Pure Kotlin.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: the source returns Flow.
            api(libs.kotlinx.coroutines.core)
            // `api`: a residence is a Country.
            api(projects.shared.kernel)
        }
    }
}
