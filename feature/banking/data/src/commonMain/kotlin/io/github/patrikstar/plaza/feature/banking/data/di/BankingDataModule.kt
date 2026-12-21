package io.github.patrikstar.plaza.feature.banking.data.di

import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.feature.banking.api.CardPaymentsSource
import io.github.patrikstar.plaza.feature.banking.api.CompletedPaymentHandler
import io.github.patrikstar.plaza.feature.banking.api.IncomingPayments
import io.github.patrikstar.plaza.feature.banking.api.ReferencedPaymentsSource
import io.github.patrikstar.plaza.feature.banking.data.DemoBankingData
import io.github.patrikstar.plaza.feature.banking.data.PaymentCodes
import io.github.patrikstar.plaza.feature.banking.data.RoomBankingRepository
import io.github.patrikstar.plaza.feature.banking.data.SimulatedRecipientBank
import io.github.patrikstar.plaza.feature.banking.database.BankingDao
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.datetime.TimeZoneContext
import org.koin.core.module.Module
import org.koin.dsl.binds
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * Needs `BankingDao` and `DatabaseTransactions` from the app database (`app:database`, ADR-027), and a
 * `CompletedPaymentHandler` from the app graph (ADR-030). One repository is also Banking's `CardPaymentsSource` for
 * other mini-apps (ADR-029), and Chat's `ReferencedPaymentsSource` and `IncomingPayments` (ADR-031). The simulated recipient's bank starts with the app: payments left pending when it was
 * closed settle without opening Banking.
 */
public val bankingDataModule: Module = module {
    single<PaymentCodes> { create(::paymentCodes) }
    single<RoomBankingRepository> { create(::roomBankingRepository) } binds
        arrayOf(
            BankingRepository::class,
            CardPaymentsSource::class,
            ReferencedPaymentsSource::class,
            IncomingPayments::class,
        )
    single<SimulatedRecipientBank>(createdAtStart = true) { create(::simulatedRecipientBank) }
}

/** Ids are random UUIDs (ADR-027); the device's time zone is read on every use: it changes when the user travels. */
private fun roomBankingRepository(
    dao: BankingDao,
    transactions: DatabaseTransactions,
    codes: PaymentCodes,
): RoomBankingRepository = RoomBankingRepository(
    dao = dao,
    transactions = transactions,
    clock = Clock.System,
    timeZone = { TimeZoneContext.System.currentTimeZone() },
    newId = { Uuid.random().toString() },
    codes = codes,
    processingTime = { Random.nextLong(MIN_PROCESSING_SECONDS, MAX_PROCESSING_SECONDS + 1).seconds },
)

private fun paymentCodes(): PaymentCodes =
    PaymentCodes(Clock.System) { Random.nextInt(CODE_BOUND).toString().padStart(CODE_LENGTH, '0') }

/** Lives as long as the app: its own scope, on a background dispatcher. */
private fun simulatedRecipientBank(
    dao: BankingDao,
    transactions: DatabaseTransactions,
    handler: CompletedPaymentHandler,
): SimulatedRecipientBank = SimulatedRecipientBank(
    dao = dao,
    transactions = transactions,
    clock = Clock.System,
    handler = handler,
    closedAccounts = setOf(DemoBankingData.CLOSED_ACCOUNT_IBAN),
    newId = { Uuid.random().toString() },
).apply { start(CoroutineScope(SupervisorJob() + Dispatchers.Default)) }

/** A few seconds: long enough to see the payment pending, short enough to watch it complete. */
private const val MIN_PROCESSING_SECONDS = 3L
private const val MAX_PROCESSING_SECONDS = 6L
private const val CODE_LENGTH = 6
private const val CODE_BOUND = 1_000_000
