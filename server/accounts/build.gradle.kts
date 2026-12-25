// Accounts, cards and the ledger every other module moves money through (ADR-036, ADR-047). The server side of
// feature:accounts.
plugins {
    alias(libs.plugins.plaza.server)
    alias(libs.plugins.koin.compiler)
}

dependencies {
    implementation(projects.feature.accounts.contract)
    implementation(projects.server.common)
    implementation(projects.shared.kernel)
    implementation(libs.ktor.server.resources)
    implementation(libs.koin.ktor)
    implementation(libs.exposed.jdbc)
}
