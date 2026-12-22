// Who a person is (ADR-037): the application, its review and the first account. The server side of feature:kyc.
plugins {
    alias(libs.plugins.plaza.server)
    alias(libs.plugins.koin.compiler)
}

dependencies {
    implementation(projects.feature.kyc.contract)
    implementation(projects.server.common)
    implementation(libs.ktor.server.resources)
    implementation(libs.koin.ktor)
    implementation(libs.exposed.jdbc)
}
