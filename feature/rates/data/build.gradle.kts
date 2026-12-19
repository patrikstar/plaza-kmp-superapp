// Exchange rates data layer (ADR-023): Frankfurter over Ktor, cached in memory. A persistent cache comes with M2.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.rates.domain)
            // Implements ExchangeRateSource for other mini-apps (ADR-026).
            implementation(projects.feature.rates.api)
            implementation(projects.core.network)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
