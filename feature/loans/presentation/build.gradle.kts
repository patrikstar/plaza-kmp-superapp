// The presentation of loans (ADR-003, ADR-005, ADR-055): the application form, the bank's answer and the loan's page.
// Pure Kotlin — consumed by Compose and by SwiftUI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: LoansRoute implements Route, and UIs work with both.
            api(projects.feature.loans.api)
            // `implementation`: domain types stay out of the public API (ViewModel constructors are internal).
            implementation(projects.feature.loans.domain)
            // A loan is paid to a current account, and the form leads to a new one.
            implementation(projects.feature.accounts.api)
            implementation(libs.koin.coreViewmodel)
            // @InjectedParam (routes as ViewModel parameters).
            implementation(libs.koin.annotations)
        }
        commonTest.dependencies {
            implementation(projects.core.testing)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
