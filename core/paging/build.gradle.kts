// Paging 3 for a UI without an adapter of its own (ADR-029 Amendment 1): SwiftUI. Compose has paging-compose.
plugins {
    alias(libs.plugins.plaza.kmp.library)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            // `api`: PagedItems takes a Flow<PagingData<…>>.
            api(libs.androidx.paging.common)
            api(libs.kotlinx.coroutines.core)
        }
        commonTest.dependencies {
            implementation(projects.core.testing)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}
