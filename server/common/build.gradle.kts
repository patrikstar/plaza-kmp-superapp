// What every feature module of the server needs (ADR-033): error responses and the signed-in user.
plugins {
    alias(libs.plugins.plaza.server)
}

dependencies {
    api(projects.shared.contract)
    api(libs.ktor.server.core)
    api(libs.ktor.server.auth)
    implementation(libs.ktor.server.callId)
    implementation(libs.ktor.server.statusPages)
}
