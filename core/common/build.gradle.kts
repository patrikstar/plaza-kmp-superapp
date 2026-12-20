// Small cross-cutting client types (ADR-004): app info, client error codes, use case interfaces, today's date.
// No Koin, no UI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.coroutines.core)
            // `api`: Today returns a LocalDate.
            api(libs.kotlinx.datetime)
        }
    }
}
