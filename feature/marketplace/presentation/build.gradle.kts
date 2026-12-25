// The marketplace's presentation (ADR-003, ADR-005, ADR-050): the feed with its search, a listing, its form, my listings.
// Pure Kotlin — consumed by Compose and, with the SwiftUI catch-up, by SwiftUI.
plugins {
    alias(libs.plugins.plaza.kmp.library)
    alias(libs.plugins.koin.compiler)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.core.presentation)
            // `api`: MarketplaceRoute implements Route, and UIs work with both.
            api(projects.core.navigation)
            // `api`: the feed's ViewModel exposes Flow<PagingData<…>>, which the UIs collect.
            api(libs.androidx.paging.common)
            // `implementation`: domain types stay out of the public API (ViewModel constructors are internal).
            implementation(projects.feature.marketplace.domain)
            // Writing to the seller (ADR-050).
            implementation(projects.feature.chat.api)
            // Buying: Transfers has the sheet that pays, and holds the money (ADR-050).
            implementation(projects.feature.transfers.api)
            implementation(libs.koin.coreViewmodel)
            // @InjectedParam (routes as ViewModel parameters).
            implementation(libs.koin.annotations)
        }
        commonTest.dependencies {
            implementation(libs.turbine)
            implementation(projects.core.testing)
            implementation(libs.kotlinx.coroutines.test)
            implementation(libs.androidx.paging.testing)
        }
    }
}
