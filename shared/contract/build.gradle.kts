// What every API of the server has in common (ADR-004, ADR-009): the error format and the common error codes.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.kotlin.serialization)
}

kotlin {
    // For the server; Android and iOS come from the convention plugin.
    jvm()

    sourceSets {
        commonMain.dependencies {
            api(libs.kotlinx.serialization.json)
        }
    }
}
