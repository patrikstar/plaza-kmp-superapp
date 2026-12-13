// Small cross-cutting client types (ADR-004): app info, client error codes, use case interfaces. No Koin, no UI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: FlowUseCase returns Flow.
            api(libs.kotlinx.coroutines.core)
        }
    }
}
