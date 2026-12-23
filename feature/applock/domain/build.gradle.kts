// App lock domain (ADR-042): when the app locks, and what the PIN may do. Knows nothing about files, sign-in or UI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: writes return Outcome (ADR-009), the status is a StateFlow.
            api(projects.core.common)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
