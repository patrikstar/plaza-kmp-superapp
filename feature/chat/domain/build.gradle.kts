// Chat domain (ADR-003, ADR-031): people, conversations and messages. Knows nothing about Room, paging, UI or who
// answers on the other side.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: models expose dates and Flow; the repository returns Outcome (ADR-009).
            api(projects.core.common)
            // `api`: a message about money has the id of its transfer (ADR-047).
            api(projects.feature.transfers.api)
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.datetime)
        }
    }
}
