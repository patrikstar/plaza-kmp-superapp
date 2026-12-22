// Accounts, cards and money (ADR-036): routes → service → store, and the exchange rates. The server side of feature:banking.
plugins {
    alias(libs.plugins.plaza.server)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.koin.compiler)
}

dependencies {
    implementation(projects.feature.banking.contract)
    implementation(projects.server.common)
    implementation(projects.shared.kernel)
    implementation(libs.ktor.server.rateLimit)
    implementation(libs.ktor.server.resources)
    implementation(libs.koin.ktor)
    implementation(libs.exposed.jdbc)
}
