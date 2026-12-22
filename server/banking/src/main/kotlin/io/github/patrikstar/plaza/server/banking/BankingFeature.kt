package io.github.patrikstar.plaza.server.banking

import io.github.patrikstar.plaza.server.common.Argon2Hasher
import io.github.patrikstar.plaza.server.common.FirstAccount
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.Mailer
import io.github.patrikstar.plaza.server.common.UserDirectory
import io.github.patrikstar.plaza.server.common.VerifiedIdentities
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.routing.routing
import java.security.SecureRandom
import java.time.Clock
import kotlinx.coroutines.launch
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create

/** @property ratesUrl where Frankfurter answers. */
class BankingConfig(val ratesUrl: String)

/**
 * Needs a [Database], [LiveConnections] and a [BankingConfig] from the assembler; [UserDirectory], [Mailer] and [Clock]
 * from `server:auth`; [VerifiedIdentities] from `server:kyc`, which gets [FirstAccount] from here.
 */
val bankingModule: Module = module {
    single<BankingStore> { create(::bankingStore) }
    single<ExchangeRates> { create(::exchangeRates) }
    single<BankingService> { create(::bankingService) }
    single<FirstAccount> { create(::firstAccount) }
}

/** The routes of the bank, and the other banks it sends payments to. Needs [bankingLimit] installed. */
fun Application.bankingFeature() {
    val service = get<BankingService>()
    routing { bankingRoutes(service) }
    val settlement = launch { settlePayments(service) }
    // Before Koin closes the database.
    monitor.subscribe(ApplicationStopping) { settlement.cancel() }
}

private fun bankingStore(database: Database) = BankingStore(database)

private fun firstAccount(service: BankingService) = FirstAccount(service::openFirstAccount)

private fun exchangeRates(config: BankingConfig, clock: Clock): ExchangeRates = FrankfurterRates(config.ratesUrl, clock)

@Suppress("LongParameterList") // What the bank stands on; Koin fills it in.
private fun bankingService(
    store: BankingStore,
    users: UserDirectory,
    identities: VerifiedIdentities,
    rates: ExchangeRates,
    mailer: Mailer,
    live: LiveConnections,
    clock: Clock,
) = BankingService(store, users, identities, rates, mailer, Argon2Hasher, live, clock, SecureRandom())
