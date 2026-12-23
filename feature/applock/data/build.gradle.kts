// App lock data layer (ADR-042): the PIN in an encrypted DataStore file, and the device's clock.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation(projects.feature.applock.domain)
            implementation(projects.core.datastore)
            implementation(libs.koin.core)
        }
        commonTest.dependencies {
            implementation(libs.okio.fakefilesystem)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
