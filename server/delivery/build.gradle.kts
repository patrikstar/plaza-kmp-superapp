// Parcels between lockers (ADR-051): only pretends to carry them. A real carrier would be another implementation of
// `DeliveryService`.
plugins {
    alias(libs.plugins.plaza.server)
    alias(libs.plugins.koin.compiler)
}

dependencies {
    implementation(projects.server.common)
    implementation(libs.koin.ktor)
    implementation(libs.exposed.jdbc)
}
