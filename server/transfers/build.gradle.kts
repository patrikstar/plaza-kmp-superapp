// Everything that moves money (ADR-047): between one's own accounts, to other people, requests for money, and the exchange
// rates. The server side of feature:transfers; it reaches accounts only through the Ledger of server:common.
plugins {
    alias(libs.plugins.plaza.server)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.koin.compiler)
}

dependencies {
    implementation(projects.feature.transfers.contract)
    implementation(projects.server.common)
    implementation(projects.shared.kernel)
    implementation(libs.ktor.server.rateLimit)
    implementation(libs.ktor.server.resources)
    implementation(libs.koin.ktor)
    implementation(libs.exposed.jdbc)
}
