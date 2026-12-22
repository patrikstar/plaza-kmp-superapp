// Ktor HTTP client and the mapping of network failures to ADR-009 codes (ADR-023). Used only by `data` modules.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
    // Only the tests' @Serializable DTO needs it; data modules apply it for their own DTOs.
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: data modules call the HttpClient and get Outcome back.
            api(libs.ktor.client.core)
            api(projects.core.common)
            // `api`: typed calls (`post(AuthApi.SignIn())`) are inline functions, compiled into the caller.
            api(libs.ktor.client.resources)
            implementation(projects.shared.contract)
            implementation(libs.ktor.client.auth)
            implementation(libs.ktor.client.contentNegotiation)
            implementation(libs.ktor.serialization.kotlinxJson)
            implementation(libs.kotlinx.serialization.json)
            implementation(libs.koin.core)
        }
        androidMain.dependencies {
            implementation(libs.ktor.client.okhttp)
        }
        iosMain.dependencies {
            implementation(libs.ktor.client.darwin)
        }
        commonTest.dependencies {
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
