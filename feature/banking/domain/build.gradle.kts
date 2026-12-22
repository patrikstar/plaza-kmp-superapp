// Banking domain (ADR-003, ADR-029): accounts, cards, the ledger and transfers between my own accounts. Knows nothing
// about Room, paging or UI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: models expose Money/Currency, dates and Flow; repositories return Outcome (ADR-009).
            api(projects.shared.kernel)
            api(projects.core.common)
            api(libs.kotlinx.coroutines.core)
            api(libs.kotlinx.datetime)
        }
        commonTest.dependencies {
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
