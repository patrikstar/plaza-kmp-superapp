// Tickets with a seat: trains, plans, orders, and passengers that only pretend (ADR-056). The server side of feature:tickets.
plugins {
    alias(libs.plugins.plaza.server)
    alias(libs.plugins.koin.compiler)
}

dependencies {
    implementation(projects.feature.tickets.contract)
    implementation(projects.server.common)
    implementation(libs.ktor.server.resources)
    implementation(libs.koin.ktor)
    implementation(libs.exposed.jdbc)
}
