package io.github.patrikstar.plaza.server.transfers

import io.github.patrikstar.plaza.feature.transfers.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentStatuses
import io.github.patrikstar.plaza.server.common.EntryKind
import io.github.patrikstar.plaza.server.common.EntryPayment
import io.github.patrikstar.plaza.server.common.EntryStatus
import io.github.patrikstar.plaza.server.common.HeldPayments
import io.github.patrikstar.plaza.server.common.HoldEnd
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.LedgerAccount
import io.github.patrikstar.plaza.server.common.LedgerEntry
import io.github.patrikstar.plaza.server.common.UnsettledMoney
import io.github.patrikstar.plaza.server.common.UserDirectory
import io.github.patrikstar.plaza.server.common.bankCurrency
import io.github.patrikstar.plaza.shared.kernel.Currency
import java.time.Clock
import java.util.UUID

/** Lets go of the money that [PaymentsService] holds (ADR-050): only whoever it is held for says when. */
internal class HeldPaymentsService(
    private val store: TransfersStore,
    private val changes: TransferChanges,
    private val ledger: Ledger,
    private val users: UserDirectory,
    private val clock: Clock,
) : HeldPayments {

    override suspend fun end(paymentId: UUID, decide: () -> HoldEnd?) {
        val held = store.transaction { findPayment(paymentId) }
        // One of the two is deleted, and the purchase with them.
        val receiverId = held?.recipient?.personId ?: return
        val payerName = users.find(listOf(held.userId))[held.userId]?.name ?: return
        changes.change(setOf(held.userId, receiverId)) {
            val end = decide() ?: return@change
            val payment = checkNotNull(records.findPayment(paymentId)) { "The held payment $paymentId is gone" }
            check(payment.heldFor != null && payment.status == PaymentStatuses.PENDING) { "$paymentId isn't held" }
            when (end) {
                HoldEnd.Release -> {
                    complete(payment, clock.millis())
                    val credit = LedgerEntry(payment.amount.amountMinor, EntryKind.PaymentIn, payerName)
                    ledger.add(accountOf(receiverId, payment.amount.currency), credit)
                }
                HoldEnd.Refund -> {
                    val from = accountOf(payment.userId, payment.amount.currency)
                    reject(payment, PaymentResponse.REJECTION_RETURNED, from, clock.millis())
                }
            }
        }
    }

    /** It can't have been closed: see [HeldMoney]. */
    private fun accountOf(userId: UUID, currency: Currency): LedgerAccount =
        ledger.openAccounts(userId).first { it.currency == currency }
}

internal class HeldMoney(private val ledger: Ledger) : UnsettledMoney {

    override fun currenciesOf(userId: UUID): Set<Currency> {
        // Whoever holds money for them, or theirs, needs this lock first.
        ledger.change(setOf(userId)) {}
        return TransfersRecords.heldCurrencies(userId).mapTo(mutableSetOf(), ::bankCurrency)
    }
}

/** The money of a pending payment stays where it went. */
internal fun TransferChange.complete(pending: PaymentRecord, now: Long) {
    records.settle(
        pending.copy(
            status = PaymentStatuses.COMPLETED,
            settledAt = now,
            version = nextVersion(pending.userId),
        ),
    )
    ledger.settle(pending.userId, pending.id, EntryStatus.Completed)
}

/** The money of a pending payment comes back to the account it left. */
internal fun TransferChange.reject(pending: PaymentRecord, rejection: String, from: LedgerAccount, now: Long) {
    records.settle(
        pending.copy(
            status = PaymentStatuses.REJECTED,
            rejection = rejection,
            settledAt = now,
            version = nextVersion(pending.userId),
        ),
    )
    ledger.settle(pending.userId, pending.id, EntryStatus.Rejected)
    ledger.add(
        from,
        LedgerEntry(
            amountMinor = pending.amount.amountMinor,
            kind = EntryKind.Refund,
            title = pending.recipientName,
            payment = EntryPayment(pending.id, EntryStatus.Rejected, pending.purpose),
        ),
    )
}
