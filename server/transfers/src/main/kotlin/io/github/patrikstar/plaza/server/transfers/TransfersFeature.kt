package io.github.patrikstar.plaza.server.transfers

import io.github.patrikstar.plaza.server.common.Argon2Hasher
import io.github.patrikstar.plaza.server.common.ExchangeRates
import io.github.patrikstar.plaza.server.common.HeldPaymentListener
import io.github.patrikstar.plaza.server.common.HeldPayments
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.server.common.Mailer
import io.github.patrikstar.plaza.server.common.PersonTransferListener
import io.github.patrikstar.plaza.server.common.UnsettledMoney
import io.github.patrikstar.plaza.server.common.UserDirectory
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.routing.routing
import java.security.SecureRandom
import java.time.Clock
import kotlinx.coroutines.launch
import org.jetbrains.exposed.v1.jdbc.Database
import org.koin.core.module.Module
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.ktor.ext.get
import org.koin.plugin.module.dsl.create
import org.koin.plugin.module.dsl.single

/** @property ratesUrl where Frankfurter answers. */
class TransfersConfig(val ratesUrl: String)

/**
 * Needs a [Database], [LiveConnections] and a [TransfersConfig] from the assembler; [UserDirectory], [Mailer] and
 * [Clock] from `server:auth`; the [Ledger] from `server:accounts`; a [PersonTransferListener], which `server:chat` is, and
 * a [HeldPaymentListener], which `server:marketplace` is. That one gets [HeldPayments] from here, everybody who closes
 * something the [UnsettledMoney], and loans the [ExchangeRates].
 */
val transfersModule: Module = module {
    single<TransfersStore> { create(::transfersStore) }
    single<ExchangeRates> { create(::exchangeRates) }
    single<EventNews>()
    single<TransferChanges>()
    single<TransfersService>()
    single<MoneyRequestsService>()
    single<PaymentsService> { create(::paymentsService) }
    single<HeldPaymentsService>() bind HeldPayments::class
    single<HeldMoney>() bind UnsettledMoney::class
}

/**
 * The routes of transfers, the other banks that payments go to, and the news about transfers for the rest of the server.
 * Needs [transfersLimit] installed.
 */
fun Application.transfersFeature() {
    val payments = get<PaymentsService>()
    val transfers = get<TransfersService>()
    val requests = get<MoneyRequestsService>()
    routing { transfersRoutes(transfers, payments, requests) }
    val store = get<TransfersStore>()
    val news = get<EventNews>()
    val listener = get<PersonTransferListener>()
    val work = launch {
        launch { settlePayments(payments) }
        launch { deliverEvents(store, news, listener) }
    }
    // Before Koin closes the database.
    monitor.subscribe(ApplicationStopping) { work.cancel() }
}

private fun transfersStore(database: Database) = TransfersStore(database)

private fun exchangeRates(config: TransfersConfig, clock: Clock): ExchangeRates =
    FrankfurterRates(config.ratesUrl, clock)

@Suppress("LongParameterList") // What payments stand on; Koin fills it in.
private fun paymentsService(
    store: TransfersStore,
    changes: TransferChanges,
    ledger: Ledger,
    users: UserDirectory,
    holds: HeldPaymentListener,
    mailer: Mailer,
    clock: Clock,
) = PaymentsService(store, changes, ledger, users, holds, mailer, Argon2Hasher, clock, SecureRandom())
