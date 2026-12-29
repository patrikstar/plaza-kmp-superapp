// The API of loans as the server and the apps both see it (ADR-004, ADR-055): routes, requests, responses, and the
// rule that says what is paid each month.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    // For the server; Android and iOS come from the convention plugin.
    jvm()

    sourceSets {
        commonMain.dependencies {
            api(libs.ktor.resources)
            api(libs.kotlinx.datetime)
            api(libs.kotlinx.serialization.json)
        }
    }
}
