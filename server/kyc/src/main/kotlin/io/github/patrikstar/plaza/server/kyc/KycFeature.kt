package io.github.patrikstar.plaza.server.kyc

import io.github.patrikstar.plaza.feature.kyc.contract.ApplicationStatuses
import io.github.patrikstar.plaza.feature.kyc.contract.KycSignal
import io.github.patrikstar.plaza.server.common.FirstAccount
import io.github.patrikstar.plaza.server.common.IdentityChecks
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.RegisteredPersons
import io.github.patrikstar.plaza.server.common.VerifiedIdentities
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.routing.routing
import java.time.Clock
import java.util.UUID
import kotlinx.coroutines.launch
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create

/**
 * Needs a [Database] and [LiveConnections] from the assembler, [Clock] and [RegisteredPersons] from `server:auth` and [FirstAccount] from
 * `server:accounts`. Gives [VerifiedIdentities] to the bank and [IdentityChecks] to `server:auth`.
 */
val kycModule: Module = module {
    single<KycStore> { create(::kycStore) }
    single<KycService> { create(::kycService) }
    single<VerifiedIdentities> { create(::verifiedIdentities) }
    single<IdentityChecks> { create(::identityChecks) }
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

/** From the store, not the service: that one needs the bank, which needs this. */
private fun verifiedIdentities(store: KycStore) = VerifiedIdentities { userId ->
    store.transaction { find(userId) }?.takeIf { it.status == ApplicationStatuses.APPROVED }?.details?.fullName
}

/** From the store, too: the service needs `server:auth`, which needs this. */
private fun identityChecks(store: KycStore, live: LiveConnections): IdentityChecks = object : IdentityChecks {
    override suspend fun isSent(userId: UUID) = store.transaction { find(userId) }?.isEditable == false

    override suspend fun profileChanged(userId: UUID) = live.send(userId, KycSignal.CHANGED)
}

private fun kycService(
    store: KycStore,
    firstAccount: FirstAccount,
    registered: RegisteredPersons,
    live: LiveConnections,
    clock: Clock,
) = KycService(store, firstAccount, registered, live, clock)
