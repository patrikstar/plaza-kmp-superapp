package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.app.database.testing.inMemoryDatabase
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.feature.split.api.BankPaymentInSplit
import io.github.patrikstar.plaza.feature.split.domain.ExpenseDraft
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.SettlementId
import io.github.patrikstar.plaza.feature.split.domain.Split
import io.github.patrikstar.plaza.feature.split.domain.SplitErrorCodes
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest

/** The link between a payment of the bank and its expense (ADR-054). */
class BankPaymentsInSplitTest {

    private val database = inMemoryDatabase()
    private val repository = RoomGroupRepository(
        dao = database.splitDao(),
        transactions = database.transactions(),
        sync = database.splitSync(),
        newId = { Uuid.random().toString() },
    )
    private val source = RoomSplitBankPaymentsSource(database.splitDao())

    @BeforeTest
    fun addSampleGroups() = runTest { database.splitDao().insertSampleGroups() }

    @AfterTest
    fun close() = database.close()

    @Test
    fun aPaymentIsFoundWithItsGroup() = runTest {
        repository.addExpense(LVIV, DINNER).getOrThrow()

        val expense = repository.observeGroupDetails(LVIV).first()!!.expenses.first()
        assertEquals(PAYMENT, expense.bankPaymentId)
        assertEquals(
            BankPaymentInSplit.Expense("lviv", "Weekend in Lviv", expense.id.value),
            source.observeBankPayments().first()[PAYMENT],
        )
        val share = GroupRepositoryExpensesSource(repository).observeMyShares("lviv").first()!!.shares
            .single { it.expenseId == expense.id.value }
        assertEquals(PAYMENT, share.bankPaymentId)
    }

    @Test
    fun aPaymentIsSplitOnlyOnceInAnyGroup() = runTest {
        repository.addExpense(LVIV, DINNER).getOrThrow()

        val again = repository.addExpense(
            GroupId("berlin"),
            DINNER.copy(amount = Money(5_00, Currency.EUR), split = Split.Equal(listOf(ME))),
        )

        assertEquals(SplitErrorCodes.PAYMENT_ALREADY_SPLIT, assertIs<Outcome.Failure>(again).error.code)
        assertEquals(
            "lviv",
            assertIs<BankPaymentInSplit.Expense>(source.observeBankPayments().first()[PAYMENT]).groupId,
        )
    }

    @Test
    fun anEditedExpenseKeepsThePayment() = runTest {
        repository.addExpense(LVIV, DINNER).getOrThrow()
        val id = repository.observeGroupDetails(LVIV).first()!!.expenses.first().id

        // The form of an expense knows nothing about where it came from.
        repository.updateExpense(LVIV, id, DINNER.copy(title = "Supper", bankPaymentId = null)).getOrThrow()

        val edited = repository.observeGroupDetails(LVIV).first()!!.expenses.first { it.id == id }
        assertEquals("Supper" to PAYMENT, edited.title to edited.bankPaymentId)
    }

    @Test
    fun aDeletedExpenseFreesThePayment() = runTest {
        repository.addExpense(LVIV, DINNER).getOrThrow()
        val id = repository.observeGroupDetails(LVIV).first()!!.expenses.first().id

        repository.deleteExpense(LVIV, id).getOrThrow()

        assertEquals(null, source.observeBankPayments().first()[PAYMENT])
        repository.addExpense(LVIV, DINNER).getOrThrow()
    }

    @Test
    fun aDebtPaidThroughTheBankIsNotAnExpense() = runTest {
        repository.settleUp(SettlementId(PAYMENT), LVIV, MemberId("taras"), ME, Money(1_00, Currency.UAH)).getOrThrow()

        assertEquals(BankPaymentInSplit.SettledDebt, source.observeBankPayments().first()[PAYMENT])
    }

    private companion object {
        const val PAYMENT = "payment-1"
        val LVIV = GroupId("lviv")
        val ME = MemberId("me")
        val DINNER = ExpenseDraft(
            title = "Dinner",
            amount = Money(300_00, Currency.UAH),
            paidBy = ME,
            split = Split.Equal(listOf(ME, MemberId("olena"))),
            bankPaymentId = PAYMENT,
        )
    }
}
