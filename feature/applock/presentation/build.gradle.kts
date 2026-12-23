// App lock presentation (ADR-003, ADR-005, ADR-042): the lock over the app, the PIN screens and the lock's settings. Pure
// Kotlin. A platform feature: no MiniApp.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: AppLockRoute implements Route, and UIs work with both.
            api(projects.core.navigation)
            // `implementation`: domain types stay out of the public API (the ViewModel constructors are internal).
            implementation(projects.feature.applock.domain)
            implementation(libs.koin.coreViewmodel)
            // `implementation`: @InjectedParam marks runtime parameters for the Koin Compiler Plugin.
            implementation(libs.koin.annotations)
        }
        commonTest.dependencies {
            implementation(projects.core.testing)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
