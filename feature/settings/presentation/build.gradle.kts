// Settings presentation (ADR-003, ADR-005, ADR-025): ViewModel and UI state. Pure Kotlin — consumed by Compose AND
// SwiftUI. A platform feature: no MiniApp.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: SettingsRoute implements Route, and UIs work with both.
            api(projects.core.navigation)
            // `api`: the UI state holds ThemeMode and AppLanguage.
            api(projects.feature.settings.api)
            // `implementation`: domain types stay out of the public API (the ViewModel constructor is internal).
            implementation(projects.feature.settings.domain)
            implementation(libs.koin.coreViewmodel)
        }
        commonTest.dependencies {
            implementation(projects.core.testing)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
