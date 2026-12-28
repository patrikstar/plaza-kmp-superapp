// Groups that share expenses (ADR-053): routes → service → store. The server side of feature:split.
plugins {
    alias(libs.plugins.plaza.server)
    alias(libs.plugins.koin.compiler)
}

dependencies {
    implementation(projects.feature.split.contract)
    implementation(projects.server.common)
    implementation(libs.ktor.server.resources)
    implementation(libs.koin.ktor)
    implementation(libs.exposed.jdbc)
}
