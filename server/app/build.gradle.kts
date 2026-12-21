// The server's assembler (ADR-032): configuration, plugins, Koin graph, database. Features are modules next to it.
plugins {
    alias(libs.plugins.plaza.server)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.koin.compiler)
    application
}

application {
    // Names the start script and the distribution folder; the default would be the project name, "app".
    applicationName = "plaza-server"
    mainClass = "io.github.patrikstar.plaza.server.app.MainKt"
}

dependencies {
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.callLogging)
    implementation(libs.ktor.server.contentNegotiation)
    implementation(libs.ktor.serialization.kotlinxJson)
    implementation(libs.koin.ktor)
    implementation(libs.koin.loggerSlf4j)
    implementation(libs.exposed.jdbc)
    implementation(libs.flyway.core)
    implementation(libs.hikari)

    runtimeOnly(libs.flyway.postgresql)
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.logback.classic)

    testImplementation(libs.ktor.server.testHost)
    testImplementation(libs.testcontainers.postgresql)
}
