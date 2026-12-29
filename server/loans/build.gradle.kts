// Loans: applications, payments and what is overdue (ADR-055). The server side of feature:loans.
plugins {
    alias(libs.plugins.plaza.server)
    alias(libs.plugins.koin.compiler)
}

dependencies {
    implementation(projects.feature.loans.contract)
    implementation(projects.server.common)
    implementation(libs.ktor.server.resources)
    implementation(libs.koin.ktor)
    implementation(libs.exposed.jdbc)
}
