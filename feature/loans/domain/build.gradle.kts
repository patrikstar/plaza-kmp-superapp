// The domain of loans (ADR-003, ADR-055): what can be asked for, what it costs, and paying it back.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: the repository is a LoansSource and returns Outcome (ADR-009).
            api(projects.feature.loans.api)
            api(projects.core.common)
        }
    }
}
