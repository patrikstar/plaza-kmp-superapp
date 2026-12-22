package io.github.patrikstar.plaza.server.kyc

import io.github.patrikstar.plaza.server.common.FirstAccount
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.routing.routing
import java.time.Clock
import kotlinx.coroutines.launch
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create

/**
 * Needs a [Database] and [LiveConnections] from the assembler, [Clock] from `server:auth` and [FirstAccount] from
 * `server:banking`.
 */
val kycModule: Module = module {
    single<KycStore> { create(::kycStore) }
    single<KycService> { create(::kycService) }
}

/** The routes of the identity check, and the review of what was sent. */
fun Application.kycFeature() {
    val service = get<KycService>()
    routing { kycRoutes(service) }
    val review = launch { reviewApplications(service) }
    // Before Koin closes the database.
    monitor.subscribe(ApplicationStopping) { review.cancel() }
}

private fun kycStore(database: Database) = KycStore(database)

private fun kycService(store: KycStore, firstAccount: FirstAccount, live: LiveConnections, clock: Clock) =
    KycService(store, firstAccount, live, clock)
