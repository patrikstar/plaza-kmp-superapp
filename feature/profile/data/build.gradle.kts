// Profile data layer (ADR-003, ADR-048): the server has the profile; here it is in memory only.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // Whose profile it is; a change of the name or the country goes into the session.
            implementation(projects.feature.auth.api)
            implementation(projects.feature.profile.domain)
            implementation(projects.feature.profile.contract)
            implementation(projects.core.network)
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(libs.ktor.client.mock)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}
