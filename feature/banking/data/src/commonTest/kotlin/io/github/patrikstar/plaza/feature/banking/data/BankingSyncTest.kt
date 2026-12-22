package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.network.MAX_RETRY_DELAY
import io.github.patrikstar.plaza.feature.banking.contract.BankingApiErrorCodes
import io.github.patrikstar.plaza.feature.banking.contract.BankingRules
import io.github.patrikstar.plaza.feature.banking.domain.AccountRules
import io.github.patrikstar.plaza.feature.banking.domain.BankingErrorCodes
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext

class BankingSyncTest {

    private val bank = BankingFixture()

    @AfterTest
    fun close() {
        bank.database.close()
    }

    @Test
    fun aLongHistoryComesInPages() = runTest {
        bank.openAccounts()
        repeat(7) { bank.server.line("everyday", 1_00, "Marta") }
        bank.server.pageSize = 4

        bank.sync.refresh().getOrThrow()

        assertEquals(8, bank.allPages(BankingFixture.EVERYDAY).size)
        assertEquals(3, bank.server.asked.size)
    }

    @Test
    fun onlyWhatChangedIsAskedFor() = runTest {
        bank.openAccounts()
        bank.sync.refresh().getOrThrow()
        bank.server.line("everyday", 12_50, "Marta")

        bank.sync.refresh().getOrThrow()

        assertEquals(listOf(0L, 4L), bank.server.asked)
        assertEquals(uah(50_012_50), bank.account(BankingFixture.EVERYDAY).balance)
    }

    @Test
    fun anAnswerThatIsAlreadyOldIsThrownAway() = runTest {
        bank.openAccounts()
        bank.server.whileAnswering = {
            bank.server.line("everyday", 12_50, "Marta")
            bank.sync.refresh().getOrThrow()
        }

        bank.sync.refresh().getOrThrow()

        assertEquals(uah(50_012_50), bank.account(BankingFixture.EVERYDAY).balance)
        assertEquals(5, bank.dao.syncedVersion())
    }

    @Test
    fun manyAtOnceEndWithTheNewestState() = runTest {
        bank.openAccounts()
        repeat(20) { bank.server.line("everyday", 1_00, "Marta") }
        bank.server.pageSize = 3

        // Real threads, not the test dispatcher: the check must hold under actual contention.
        withContext(Dispatchers.Default) { List(8) { async { bank.sync.refresh() } }.awaitAll() }
            .forEach { it.getOrThrow() }

        assertEquals(21, bank.allPages(BankingFixture.EVERYDAY).size)
        assertEquals(24, bank.dao.syncedVersion())
    }

    @Test
    fun nothingIsWrittenAfterASignOut() = runTest {
        bank.openAccounts()
        bank.server.whileAnswering = { bank.user.value = null }

        bank.sync.refresh().getOrThrow()

        assertNull(bank.dao.syncedVersion())
        assertTrue(bank.dao.observeAccounts().first().isEmpty())
    }

    @Test
    fun aForgottenRecipientGoesAway() = runTest {
        bank.openAccounts()
        bank.server.recipient("Olena", "UA213223130000026007233566001", lastUsedAt = 1)
        bank.sync.refresh().getOrThrow()
        assertEquals(listOf("Olena"), bank.repository.observeRecipients().first().map { it.name })

        bank.server.forgetRecipients()
        bank.sync.refresh().getOrThrow()

        assertTrue(bank.repository.observeRecipients().first().isEmpty())
    }

    @Test
    fun aFailureIsPassedOn() = runTest {
        bank.server.failure = offline

        assertEquals(offline, assertIs<Outcome.Failure>(bank.sync.refresh()).error)
    }

    @Test
    fun aSignalBringsTheChangeAndALostConnectionIsOpenedAgain() = runTest {
        bank.openAccounts()
        backgroundScope.launch { bank.sync.run() }
        until { bank.server.connections.size == 1 && bank.dao.syncedVersion() == 4L }

        bank.server.line("everyday", 1_00, "Marta")
        bank.server.connections.last().send(Unit)
        until { bank.dao.syncedVersion() == 5L }

        bank.server.line("everyday", 1_00, "Marta")
        bank.server.connections.last().close()
        until { bank.server.connections.size == 2 && bank.dao.syncedVersion() == 6L }
    }

    @Test
    fun anAccountOfAKindThisAppDoesNotKnowIsLeftOut() = runTest {
        bank.openAccounts()
        bank.server.account("house", "House", "UAH", kind = "loan")
        bank.server.line("house", -1_00, "Plaza")

        bank.sync.refresh().getOrThrow()

        assertEquals(listOf("Everyday", "Travel"), bank.repository.observeAccounts().first().map { it.name })
        assertEquals(2, bank.repository.observeCards().first().size)
    }

    @Test
    fun theAppOffersWhatTheServerAccepts() {
        assertEquals(BankingRules.CURRENCIES, AccountRules.CURRENCIES.map { it.code })
        assertEquals(BankingApiErrorCodes.CURRENCY_TAKEN, BankingErrorCodes.CURRENCY_TAKEN)
        assertEquals(BankingApiErrorCodes.IDENTITY_REQUIRED, BankingErrorCodes.IDENTITY_REQUIRED)
        assertEquals(BankingRules.MAX_ACCOUNT_NAME_LENGTH, AccountRules.MAX_NAME_LENGTH)
    }

    /** Room answers on its own threads, so the virtual clock alone doesn't bring the result. */
    private suspend fun until(condition: suspend () -> Boolean) {
        repeat(ATTEMPTS) {
            if (condition()) return
            delay(MAX_RETRY_DELAY)
            withContext(Dispatchers.Default) { delay(ROOM_SETTLE_MILLIS) }
        }
        error("It never happened")
    }

    private companion object {
        const val ATTEMPTS = 100
        const val ROOM_SETTLE_MILLIS = 20L
    }
}
