// Split data layer (ADR-003): repository implementations. For now in-memory; Ktor + DB come later.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.split.domain)
            // Implements SplitExpensesSource for other mini-apps (ADR-026).
            implementation(projects.feature.split.api)
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}
