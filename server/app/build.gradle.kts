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
    implementation(projects.server.accounts)
    implementation(projects.server.auth)
    implementation(projects.server.chat)
    implementation(projects.server.common)
    implementation(projects.server.delivery)
    implementation(projects.server.kyc)
    implementation(projects.server.loans)
    implementation(projects.server.marketplace)
    implementation(projects.server.split)
    implementation(projects.server.subscriptions)
    implementation(projects.server.tickets)
    implementation(projects.server.transfers)
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.netty)
    implementation(libs.ktor.server.callId)
    implementation(libs.ktor.server.callLogging)
    implementation(libs.ktor.server.contentNegotiation)
    implementation(libs.ktor.server.rateLimit)
    implementation(libs.ktor.server.resources)
    implementation(libs.ktor.server.statusPages)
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
    testImplementation(projects.feature.accounts.contract)
    testImplementation(projects.feature.auth.contract)
    testImplementation(projects.feature.profile.contract)
    testImplementation(projects.feature.chat.contract)
    testImplementation(projects.feature.kyc.contract)
    testImplementation(projects.feature.loans.contract)
    testImplementation(projects.feature.marketplace.contract)
    testImplementation(projects.feature.split.contract)
    testImplementation(projects.feature.subscriptions.contract)
    testImplementation(projects.feature.tickets.contract)
    testImplementation(projects.feature.transfers.contract)
    testImplementation(libs.testcontainers.postgresql)
}

// Deletes everything in the local database and fills it with accounts to test with (docs/guides/run-server.md).
tasks.register<JavaExec>("seedTestAccounts") {
    group = "application"
    description = "Empties the local database and fills it with test accounts."
    classpath = sourceSets.test.get().runtimeClasspath
    mainClass = "io.github.patrikstar.plaza.server.app.TestAccountsKt"
}
