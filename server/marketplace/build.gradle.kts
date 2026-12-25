// What people sell to each other (ADR-050): listings, their photos and the search. The server side of feature:marketplace.
plugins {
    alias(libs.plugins.plaza.server)
    alias(libs.plugins.koin.compiler)
}

dependencies {
    implementation(projects.feature.marketplace.contract)
    implementation(projects.server.common)
    implementation(libs.ktor.server.rateLimit)
    implementation(libs.ktor.server.resources)
    implementation(libs.koin.ktor)
    implementation(libs.exposed.jdbc)
}
