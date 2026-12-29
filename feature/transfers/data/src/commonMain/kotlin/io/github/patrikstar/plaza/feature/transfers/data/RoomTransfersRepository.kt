package io.github.patrikstar.plaza.feature.transfers.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.flatMap
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.outcome.map
import io.github.patrikstar.plaza.core.common.outcome.onError
import io.github.patrikstar.plaza.core.common.outcome.onSuccess
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.feature.accounts.api.AccountsSource
import io.github.patrikstar.plaza.feature.transfers.api.TransferId
import io.github.patrikstar.plaza.feature.transfers.api.TransferSummary
import io.github.patrikstar.plaza.feature.transfers.database.TransfersDao
import io.github.patrikstar.plaza.feature.transfers.domain.MoneyRequest
import io.github.patrikstar.plaza.feature.transfers.domain.Payment
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentCode
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentId
import io.github.patrikstar.plaza.feature.transfers.domain.PaymentRequest
import io.github.patrikstar.plaza.feature.transfers.domain.Recipient
import io.github.patrikstar.plaza.feature.transfers.domain.TransferRequest
import io.github.patrikstar.plaza.feature.transfers.domain.TransfersErrorCodes
import io.github.patrikstar.plaza.feature.transfers.domain.TransfersRepository
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.ExchangeRate
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.TimeZone

/**
 * The copy of transfers in the app database (ADR-027, ADR-036, ADR-047): reads come from Room, writes go to the [server],
 * and [sync] brings back what they changed. The money itself is on the [accounts], which are asked to catch up, too.
 *
 * @param timeZone read on every call: it changes when the user travels.
 */
internal class RoomTransfersRepository(
    private val dao: TransfersDao,
    private val server: TransfersServer,
    private val sync: TransfersSync,
    private val accounts: AccountsSource,
    private val currentUser: CurrentUser,
    private val timeZone: () -> TimeZone,
) : TransfersRepository {

    override suspend fun rate(from: Currency, to: Currency): Outcome<ExchangeRate> = server.rate(from, to)

    override suspend fun transfer(request: TransferRequest): Outcome<Unit> =
        server.transfer(request).thenShown().orAlreadyMade()

    override suspend fun requestPaymentCode(request: PaymentRequest): Outcome<PaymentCode> = server.requestCode(request)

    override suspend fun sendPayment(request: PaymentRequest): Outcome<PaymentId> =
        server.pay(request).thenShown().orAlreadyMade().map { PaymentId(request.key.value) }

    override suspend fun personCurrencies(personId: String): Outcome<Set<String>> = server.personCurrencies(personId)

    override suspend fun requestMoney(request: MoneyRequest): Outcome<Unit> =
        server.requestMoney(request).thenShown().orAlreadyMade()

    override suspend fun decline(id: TransferId): Outcome<Unit> = server.decline(id).thenShown().orAlreadyMade()

    override suspend fun cancel(id: TransferId): Outcome<Unit> = server.cancel(id).thenShown().orAlreadyMade()

    override fun observeAll(): Flow<Map<TransferId, TransferSummary>> =
        combine(dao.observePersonTransfers(), currentUser.id) { rows, myId ->
            buildMap {
                rows.forEach { row -> row.toSummary(myId)?.let { put(TransferId(row.id), it) } }
            }
        }.distinctUntilChanged()

    override fun observeRecipients(): Flow<List<Recipient>> = flow {
        if (dao.syncedVersion() == null) sync.refresh().getOrThrow()
        emitAll(dao.observeRecipients().map { rows -> rows.mapNotNull { it.toDomain() } }.distinctUntilChanged())
    }

    override fun observePayment(id: PaymentId): Flow<Payment?> = flow {
        // Sent a moment ago, and the connection was lost before the copy got here.
        if (dao.payment(id.value) == null) sync.refresh()
        emitAll(dao.observePayment(id.value).map { it?.toDomain(timeZone()) }.distinctUntilChanged())
    }

    /**
     * Brings the change here before the screen goes on. When only this fails the change is still made: it comes with the
     * next signal or connection.
     */
    private suspend fun Outcome<Unit>.thenShown(): Outcome<Unit> = onSuccess { refresh() }

    /**
     * An earlier try was made and its answer lost, or the other person was faster: what happened instead may not be here
     * yet, and the screen is about to show it.
     */
    private suspend fun Outcome<Unit>.orAlreadyMade(): Outcome<Unit> =
        onError { if (it.isAboutAnEarlierChange()) refresh() }

    private fun AppError.isAboutAnEarlierChange(): Boolean =
        code == TransfersErrorCodes.IDEMPOTENCY_CONFLICT || code == TransfersErrorCodes.REQUEST_CLOSED

    /** The accounts even when the transfers fail: they may still come. */
    override suspend fun refresh(): Outcome<Unit> {
        val transfers = sync.refresh()
        val accounts = accounts.refresh()
        return transfers.flatMap { accounts }
    }
}
