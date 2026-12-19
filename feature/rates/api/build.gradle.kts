// Exchange rates' public surface for other mini-apps (ADR-004, ADR-026): one rate between two currencies. Pure Kotlin.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: rates are kernel types; the source returns Outcome (ADR-009).
            api(projects.shared.kernel)
            api(projects.core.common)
        }
    }
}
