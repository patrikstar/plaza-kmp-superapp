// What other features see of Chat (ADR-004, ADR-050): its routes, and how to start writing to somebody. Pure Kotlin.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: DirectChats returns Outcome, ChatRoute implements Route.
            api(projects.core.common)
            api(projects.core.navigation)
        }
    }
}
