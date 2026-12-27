// What every feature module of the server needs (ADR-033): error responses, the signed-in user, emails, secrets, live
// connections.
plugins {
    alias(libs.plugins.plaza.server)
}

dependencies {
    api(projects.shared.contract)
    api(projects.shared.kernel)
    api(libs.ktor.server.core)
    api(libs.ktor.server.auth)
    api(libs.ktor.server.rateLimit)
    api(libs.exposed.jdbc)
    implementation(libs.ktor.server.callId)
    implementation(libs.ktor.server.statusPages)
    implementation(libs.angus.mail)
    implementation(libs.password4j)
}
