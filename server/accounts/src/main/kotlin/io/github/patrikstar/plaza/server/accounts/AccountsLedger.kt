package io.github.patrikstar.plaza.server.accounts

import io.github.patrikstar.plaza.feature.accounts.contract.AccountKinds
import io.github.patrikstar.plaza.feature.accounts.contract.AccountsSignal
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionKinds
import io.github.patrikstar.plaza.feature.accounts.contract.TransactionStatuses
import io.github.patrikstar.plaza.server.common.EntryKind
import io.github.patrikstar.plaza.server.common.EntryStatus
import io.github.patrikstar.plaza.server.common.Ledger
import io.github.patrikstar.plaza.server.common.LedgerAccount
import io.github.patrikstar.plaza.server.common.LedgerCard
import io.github.patrikstar.plaza.server.common.LedgerEntry
import io.github.patrikstar.plaza.server.common.LedgerWriter
import io.github.patrikstar.plaza.server.common.LiveConnections
import io.github.patrikstar.plaza.shared.kernel.Currency
import java.time.Clock
import java.util.UUID
import java.util.random.RandomGenerator

/** Works in whatever transaction is open on the thread: [AccountsRecords] do too. */
internal class AccountsLedger(
    private val live: LiveConnections,
    private val clock: Clock,
    random: RandomGenerator,
) : Ledger {
    private val numbers = PlazaNumbers(random)

    override fun find(accountId: UUID): LedgerAccount? = AccountsRecords.findAccount(accountId)?.toLedgerAccount()

    override fun findLoan(accountId: UUID): LedgerAccount? =
        AccountsRecords.findLoanAccount(accountId)?.toLedgerAccount()

    override fun findByIban(iban: String): LedgerAccount? = AccountsRecords.findAccountByIban(iban).ifOpen()?.takeIf {
        it.isCurrent
    }

    override fun findByCard(number: String): LedgerAccount? = AccountsRecords.findCardByNumber(number)?.openAccount()

    override fun findCard(cardId: UUID): LedgerCard? = AccountsRecords.findCard(cardId)?.let { card ->
        card.openAccount()?.let { LedgerCard(card.id, it, card.isFrozen) }
    }

    override fun openAccounts(userId: UUID): List<LedgerAccount> =
        AccountsRecords.accounts(userId).filter { it.isOpen && it.isCurrent }.map { it.toLedgerAccount() }

    override fun change(owners: Set<UUID>, block: LedgerWriter.() -> Unit): Set<UUID> {
        val customers = AccountsRecords.lockCustomers(owners)
        Writer(customers).block()
        return customers.values.filter { it.isChanged }
            .onEach(AccountsRecords::saveVersion)
            .mapTo(mutableSetOf()) { it.userId }
    }

    override fun announce(owners: Set<UUID>) = owners.forEach { live.send(it, AccountsSignal.CHANGED) }

    private inner class Writer(private val customers: Map<UUID, Customer>) : LedgerWriter {

        override fun balance(account: LedgerAccount): Long =
            AccountsRecords.balances(listOf(account.id))[account.id] ?: 0

        override fun add(account: LedgerAccount, entry: LedgerEntry) {
            val owner = customers.getValue(account.userId)
            AccountsRecords.addLine(
                LedgerLine(
                    id = UUID.randomUUID(),
                    userId = owner.userId,
                    accountId = account.id,
                    amountMinor = entry.amountMinor,
                    kind = entry.kind.toContract(),
                    title = entry.title,
                    paymentId = entry.payment?.id,
                    occurredAt = clock.millis(),
                    version = owner.nextVersion(),
                    status = entry.payment?.status?.toContract(),
                    purpose = entry.payment?.purpose,
                    cardId = entry.card?.id,
                    categoryKey = entry.card?.categoryKey,
                ),
            )
        }

        override fun openLoan(id: UUID, userId: UUID, currency: Currency): LedgerAccount {
            val customer = customers.getValue(userId)
            val loan = AccountRecord(
                id = id,
                userId = customer.userId,
                kind = AccountKinds.LOAN,
                name = LOAN_NAME,
                iban = AccountsRecords.newIban(numbers),
                currency = currency,
                openedAt = clock.millis(),
            )
            check(AccountsRecords.addAccount(loan)) { "There is an account with the id of the loan $id" }
            return loan.toLedgerAccount()
        }

        override fun closeLoan(account: LedgerAccount) {
            check(balance(account) == 0L) { "The loan ${account.id} isn't paid back" }
            AccountsRecords.closeAccount(account.id, clock.millis())
        }

        override fun settle(userId: UUID, paymentId: UUID, status: EntryStatus) = AccountsRecords.settleLine(
            userId = userId,
            paymentId = paymentId,
            status = status.toContract(),
            version = customers.getValue(userId).nextVersion(),
        )
    }
}

/** `null` when the card is closed, or its account is. */
private fun CardRecord.openAccount(): LedgerAccount? =
    if (isOpen) AccountsRecords.findAccount(accountId).ifOpen() else null

private fun AccountRecord?.ifOpen(): LedgerAccount? = this?.takeIf { it.isOpen }?.toLedgerAccount()

private fun AccountRecord.toLedgerAccount() = LedgerAccount(id, userId, name, currency, isOpen, isCurrent)

private fun EntryKind.toContract(): String = when (this) {
    EntryKind.TransferIn -> TransactionKinds.TRANSFER_IN
    EntryKind.TransferOut -> TransactionKinds.TRANSFER_OUT
    EntryKind.PaymentIn -> TransactionKinds.PAYMENT_IN
    EntryKind.PaymentOut -> TransactionKinds.PAYMENT_OUT
    EntryKind.Refund -> TransactionKinds.REFUND
    EntryKind.CardPayment -> TransactionKinds.CARD_PAYMENT
    EntryKind.Interest -> TransactionKinds.INTEREST
    EntryKind.LoanPayout -> TransactionKinds.LOAN_PAYOUT
    EntryKind.LoanPayment -> TransactionKinds.LOAN_PAYMENT
}

private fun EntryStatus.toContract(): String = when (this) {
    EntryStatus.Pending -> TransactionStatuses.PENDING
    EntryStatus.Completed -> TransactionStatuses.COMPLETED
    EntryStatus.Rejected -> TransactionStatuses.REJECTED
}

/** Nobody reads it: `server:loans` tells the customer what is owed. */
private const val LOAN_NAME = "Loan"
