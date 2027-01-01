package io.github.patrikstar.plaza.server.app

import io.github.patrikstar.plaza.server.accounts.accountsFeature
import io.github.patrikstar.plaza.server.app.health.HealthCheck
import io.github.patrikstar.plaza.server.app.health.healthRoutes
import io.github.patrikstar.plaza.server.auth.authFeature
import io.github.patrikstar.plaza.server.auth.authLimit
import io.github.patrikstar.plaza.server.chat.chatFeature
import io.github.patrikstar.plaza.server.chat.chatLimit
import io.github.patrikstar.plaza.server.common.problemDetails
import io.github.patrikstar.plaza.server.delivery.deliveryFeature
import io.github.patrikstar.plaza.server.kyc.kycFeature
import io.github.patrikstar.plaza.server.loans.loansFeature
import io.github.patrikstar.plaza.server.marketplace.marketplaceFeature
import io.github.patrikstar.plaza.server.marketplace.marketplaceLimit
import io.github.patrikstar.plaza.server.split.splitFeature
import io.github.patrikstar.plaza.server.split.splitLimits
import io.github.patrikstar.plaza.server.subscriptions.subscriptionsFeature
import io.github.patrikstar.plaza.server.tickets.ticketsFeature
import io.github.patrikstar.plaza.server.transfers.transfersFeature
import io.github.patrikstar.plaza.server.transfers.transfersLimit
import io.ktor.serialization.kotlinx.json.json
import io.ktor.server.application.Application
import io.ktor.server.application.install
import io.ktor.server.plugins.callid.CallId
import io.ktor.server.plugins.callid.callIdMdc
import io.ktor.server.plugins.calllogging.CallLogging
import io.ktor.server.plugins.contentnegotiation.ContentNegotiation
import io.ktor.server.plugins.ratelimit.RateLimit
import io.ktor.server.plugins.statuspages.StatusPages
import io.ktor.server.resources.Resources
import io.ktor.server.routing.routing
import java.util.UUID
import kotlinx.serialization.json.Json
import org.koin.ktor.ext.get
import org.koin.ktor.plugin.Koin
import org.koin.logger.slf4jLogger

/** The whole server. Doesn't start without its database: a server that can't answer anything must not look alive. */
internal fun Application.plazaServer() {
    install(Koin) {
        slf4jLogger()
        modules(serverModule)
    }
    configureServer()
}

/** Everything after the Koin graph is loaded; tests load [serverModule] with their own [ServerConfig]. */
internal fun Application.configureServer() {
    install(CallId) {
        generate { UUID.randomUUID().toString() }
    }
    // The id is in every log line of a request and in its error response (ADR-009).
    install(CallLogging) { callIdMdc(TRACE_ID) }
    install(ContentNegotiation) {
        // A newer app may send more than this server knows.
        json(Json { ignoreUnknownKeys = true })
    }
    install(StatusPages) { problemDetails() }
    install(Resources)
    // Installed once for the whole server; each feature has limits of its own.
    install(RateLimit) {
        authLimit()
        chatLimit()
        splitLimits()
        marketplaceLimit()
        transfersLimit()
    }

    val healthCheck = get<HealthCheck>()
    routing {
        healthRoutes(healthCheck)
    }
    authFeature()
    accountsFeature()
    chatFeature()
    deliveryFeature()
    kycFeature()
    loansFeature()
    marketplaceFeature()
    splitFeature()
    subscriptionsFeature()
    ticketsFeature()
    transfersFeature()
}

/** The same name as in `logback.xml`. */
private const val TRACE_ID = "traceId"
