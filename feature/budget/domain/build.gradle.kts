// Budget domain (ADR-003, ADR-026, ADR-029): categories, expenses, the month summary and the Split and card-payment
// imports. Knows nothing about Room or UI; reads Split, Banking and exchange rates only through their `api` modules.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: models expose Money/Currency, dates and Flow; repositories return Outcome (ADR-009).
            api(projects.shared.kernel)
            api(projects.core.common)
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.datetime)
            // The import use case reads Split's expenses and converts with today's rate.
            api(projects.feature.split.api)
            api(projects.feature.rates.api)
            // Card payments are imported too (ADR-029).
            api(projects.feature.accounts.api)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
