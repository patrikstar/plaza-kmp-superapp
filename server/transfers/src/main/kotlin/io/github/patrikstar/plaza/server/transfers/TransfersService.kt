package io.github.patrikstar.plaza.server.transfers

import io.github.patrikstar.plaza.feature.transfers.contract.OwnTransferRequest
import io.github.patrikstar.plaza.feature.transfers.contract.PaymentResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PersonResponse
import io.github.patrikstar.plaza.feature.transfers.contract.PersonTransferResponse
import io.github.patrikstar.plaza.feature.transfers.contract.RateResponse
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientAccountDto
import io.github.patrikstar.plaza.feature.transfers.contract.RecipientResponse
import io.github.patrikstar.plaza.feature.transfers.contract.TransferChangesResponse
import io.github.patrikstar.plaza.feature.transfers.contract.TransfersApiErrorCodes
import io.github.patrikstar.plaza.server.common.EntryKind
import io.github.patrikstar.plaza.server.common.ExchangeRates
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.LedgerAccount
import io.github.patrikstar.plaza.server.common.LedgerEntry
import io.github.patrikstar.plaza.server.common.UserDirectory
import io.github.patrikstar.plaza.server.common.conflict
import io.github.patrikstar.plaza.server.common.refused
import io.github.patrikstar.plaza.server.common.uuid
import io.github.patrikstar.plaza.shared.kernel.Money
import java.time.Clock
import java.util.UUID

/** What someone sees of their transfers, and transfers between their own accounts (ADR-036, ADR-047). */
internal class TransfersService(
    private val store: TransfersStore,
    private val changes: TransferChanges,
    private val ledger: Ledger,
    private val users: UserDirectory,
    private val rates: ExchangeRates,
    private val clock: Clock,
) {
    suspend fun changes(userId: UUID, after: Long): TransferChangesResponse = store.transaction {
        // First: a change made in between is then sent again next time, not skipped.
        val version = version(userId)
        val payments = paymentsAfter(userId, after, limit = PAGE_SIZE + 1)
        val shared = sharedAfter(userId, after, limit = PAGE_SIZE + 1)
        val versions = (payments.map { it.version } + shared.map { it.versionFor(userId) }).sorted()
        val hasMore = versions.size > PAGE_SIZE
        // Both lists end at one version, or what is left of the shorter one would be skipped next time.
        val upTo = if (hasMore) versions[PAGE_SIZE - 1] else version
        TransferChangesResponse(
            version = upTo,
            payments = payments.filter { it.version <= upTo }.map { it.toResponse() },
            personTransfers = shared.filter { it.versionFor(userId) <= upTo }.map { it.toResponse() },
            recipients = recipients(userId).map { RecipientResponse(it.name, it.number.toDto(), it.lastUsedAt) },
            hasMore = hasMore,
        )
    }

    suspend fun rate(from: String, to: String): RateResponse =
        RateResponse(rates.rate(requireCurrency("from", from), requireCurrency("to", to)).toPlainString())

    /** Only what they can receive: neither their numbers nor their money. */
    suspend fun person(personId: String): PersonResponse {
        val id = uuid(personId)
        if (users.find(listOf(id)).isEmpty()) throw personNotFound()
        return PersonResponse(store.transaction { ledger.openAccounts(id) }.map { it.currency.code })
    }

    suspend fun transfer(userId: UUID, transferId: String, request: OwnTransferRequest) {
        val id = uuid(transferId)
        val fromId = uuid(request.fromAccountId)
        val toId = uuid(request.toAccountId)
        requireAmount(request.amountMinor)
        if (fromId == toId) throw sameAccount()

        val (from, to, isDone) = store.transaction {
            Triple(requireOwnAccount(fromId, userId), requireOwnAccount(toId, userId), findOwnTransfer(id) != null)
        }
        // Asked outside the transaction: another server may be slow, and the lock would keep everything else waiting.
        val rate = if (from.currency == to.currency || isDone) null else rates.rate(from.currency, to.currency)

        changes.change(setOf(userId)) {
            records.findOwnTransfer(id)?.let { existing ->
                val isSame = existing.fromAccountId == fromId && existing.toAccountId == toId &&
                    existing.debitMinor == request.amountMinor
                if (!isSame) throw idempotencyConflict()
                return@change
            }
            // Closed in the meantime?
            if (!requireOwnAccount(fromId, userId).isOpen || !requireOwnAccount(toId, userId).isOpen) {
                throw accountNotFound()
            }
            // The user agreed to the amount they saw, not to whatever the rate is now.
            if (rate?.toPlainString() != request.rate) {
                throw conflict(TransfersApiErrorCodes.RATE_CHANGED, "The rate is ${rate?.toPlainString()} now")
            }
            if (ledger.balance(from) < request.amountMinor) throw insufficientFunds()
            val debit = Money(request.amountMinor, from.currency)
            val credit = rate?.convert(debit) ?: debit
            if (!credit.isPositive) throw refused(TransfersApiErrorCodes.AMOUNT_TOO_SMALL, "Nothing would arrive")
            records.addOwnTransfer(
                OwnTransferRecord(
                    id = id,
                    fromAccountId = fromId,
                    toAccountId = toId,
                    debitMinor = debit.amountMinor,
                    creditMinor = credit.amountMinor,
                    rate = rate?.toPlainString(),
                    occurredAt = clock.millis(),
                ),
            )
            ledger.add(from, LedgerEntry(-debit.amountMinor, EntryKind.TransferOut, to.name))
            ledger.add(to, LedgerEntry(credit.amountMinor, EntryKind.TransferIn, from.name))
        }
    }

    /** Also a closed one: for what may have been done before it was closed, and is only repeated. */
    private fun requireOwnAccount(id: UUID, userId: UUID): LedgerAccount =
        ledger.find(id)?.takeIf { it.userId == userId } ?: throw accountNotFound()

    private companion object {
        const val PAGE_SIZE = 200
    }
}

private fun RecipientNumber.toDto() = RecipientAccountDto(kind, value)

private fun PaymentRecord.toResponse() = PaymentResponse(
    id = id.toString(),
    accountId = accountId.toString(),
    recipientName = recipientName,
    recipient = recipient.toDto(),
    amountMinor = amount.amountMinor,
    currency = amount.currency.code,
    status = status,
    rejection = rejection,
    purpose = purpose,
    reference = reference,
    sentAt = sentAt,
    settledAt = settledAt,
)

private fun SharedTransferRecord.toResponse() = PersonTransferResponse(
    id = id.toString(),
    kind = kind,
    payerId = payerId.toString(),
    receiverId = receiverId.toString(),
    amountMinor = amount.amountMinor,
    currency = amount.currency.code,
    status = status,
)
