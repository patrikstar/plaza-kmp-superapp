// Chats between accounts (ADR-035): routes → service → store, and the live connections. The server side of feature:chat.
plugins {
    alias(libs.plugins.plaza.server)
    alias(libs.plugins.koin.compiler)
}

dependencies {
    implementation(projects.feature.chat.contract)
    implementation(projects.server.common)
    implementation(libs.ktor.server.rateLimit)
    implementation(libs.ktor.server.resources)
    implementation(libs.ktor.server.websockets)
    implementation(libs.koin.ktor)
    implementation(libs.exposed.jdbc)
}
