// Accounts and sign-in (ADR-033): routes → service → store. The server side of feature:auth.
plugins {
    alias(libs.plugins.plaza.server)
    alias(libs.plugins.koin.compiler)
}

dependencies {
    implementation(projects.feature.auth.contract)
    implementation(projects.server.common)
    implementation(libs.ktor.server.authJwt)
    implementation(libs.ktor.server.rateLimit)
    implementation(libs.ktor.server.resources)
    implementation(libs.koin.ktor)
    implementation(libs.exposed.jdbc)
    implementation(libs.exposed.javaTime)
    implementation(libs.password4j)
    implementation(libs.angus.mail)

    testImplementation(libs.kotlinx.coroutines.test)
}
