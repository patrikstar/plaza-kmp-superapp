// The identity check's data layer (ADR-037): the application is on the server and only in memory here.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.kyc.domain)
            implementation(projects.feature.kyc.contract)
            implementation(projects.core.network)
            // Implements IdentityStatusSource for Banking.
            implementation(projects.feature.kyc.api)
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.turbine)
        }
    }
}
