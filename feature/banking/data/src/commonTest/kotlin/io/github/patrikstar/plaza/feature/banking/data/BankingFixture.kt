package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.feature.banking.api.CompletedPayment
import io.github.patrikstar.plaza.feature.banking.domain.AccountId
import io.github.patrikstar.plaza.feature.banking.domain.BankAccount
import io.github.patrikstar.plaza.feature.banking.domain.BankTransaction
import io.github.patrikstar.plaza.feature.banking.domain.TransactionCursor
import io.github.patrikstar.plaza.feature.banking.domain.TransactionQuery
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.datetime.TimeZone

/** The whole data layer on one in-memory database, with a hand-driven server. */
internal class BankingFixture {
    val database = inMemoryDatabase()
    val dao = database.bankingDao()
    val server = FakeBankingServer()
    val user = MutableStateFlow<String?>("me")
    private val currentUser = object : CurrentUser {
        override val id = user
    }
    val sync = BankingSync(dao, database.transactions(), server, currentUser)
    val repository = RoomBankingRepository(dao, server, sync) { TimeZone.UTC }

    val told = mutableListOf<CompletedPayment>()
    var handlerAccepts = true
    val delivery = PaymentDelivery(dao) { payment ->
        told += payment
        handlerAccepts
    }

    /** Hryvnias and euros, with money on both. */
    fun openAccounts() {
        server.account(EVERYDAY.value, "Everyday", "UAH")
        server.account(TRAVEL.value, "Travel", "EUR")
        server.line(EVERYDAY.value, 50_000_00, "Plaza", at = "2026-12-01T09:00:00Z", kind = "welcome_bonus")
        server.line(TRAVEL.value, 1_000_00, "Plaza", at = "2026-12-01T09:00:00Z", kind = "welcome_bonus")
    }

    suspend fun account(id: AccountId): BankAccount = repository.observeAccounts().first().first { it.id == id }

    suspend fun allPages(
        accountId: AccountId,
        query: TransactionQuery = TransactionQuery(),
        pageSize: Int = 50,
    ): List<BankTransaction> {
        val result = mutableListOf<BankTransaction>()
        var cursor: TransactionCursor? = null
        do {
            val page = repository.transactionsPage(accountId, query, cursor, pageSize).getOrThrow()
            result += page.transactions
            cursor = page.next
        } while (cursor != null)
        return result
    }

    companion object {
        val EVERYDAY = AccountId("everyday")
        val TRAVEL = AccountId("travel")
    }
}

internal val offline = AppError(ClientErrorCodes.NO_CONNECTION)

internal fun uah(minor: Long) = Money(minor, Currency.UAH)

internal fun eur(minor: Long) = Money(minor, Currency.EUR)
