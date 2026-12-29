// The identity check's public surface for other mini-apps (ADR-004, ADR-037): whether the bank knows who I am. Pure Kotlin.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: the source returns Flow and Outcome.
            api(projects.core.common)
            api(libs.kotlinx.coroutines.core)
        }
    }
}
