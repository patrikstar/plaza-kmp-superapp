// What people pay for again and again, and the catalogue of services (ADR-052). The server side of feature:subscriptions.
plugins {
    alias(libs.plugins.plaza.server)
    alias(libs.plugins.koin.compiler)
}

dependencies {
    implementation(projects.feature.subscriptions.contract)
    implementation(projects.server.common)
    implementation(libs.ktor.server.resources)
    implementation(libs.koin.ktor)
    implementation(libs.exposed.jdbc)
}
