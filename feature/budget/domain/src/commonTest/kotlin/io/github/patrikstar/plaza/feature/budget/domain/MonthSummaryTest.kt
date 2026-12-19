package io.github.patrikstar.plaza.feature.budget.domain

import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlinx.datetime.LocalDate
import kotlinx.datetime.YearMonth

class MonthSummaryTest {

    private val food = category(1, limit = 1_000_00)
    private val transport = category(2, limit = 500_00)
    private val other = category(3, limit = null)

    @Test
    fun everyCategoryIsListedInOrderEvenWithoutSpending() {
        val summary = summary(expense(1, food, 200_00))

        assertEquals(listOf(food, transport, other), summary.categories.map { it.category })
        assertEquals(listOf(uah(200_00), uah(0), uah(0)), summary.categories.map { it.spent })
    }

    @Test
    fun spendingAddsUpPerCategoryAndInTotal() {
        val summary = summary(expense(1, food, 200_00), expense(2, food, 300_00), expense(3, other, 50_00))

        assertEquals(uah(500_00), summary.categories.first().spent)
        assertEquals(uah(550_00), summary.totalSpent)
    }

    @Test
    fun theTotalLimitCountsOnlyCategoriesWithALimit() {
        assertEquals(uah(1_500_00), summary().totalLimit)
        assertNull(monthSummary(DECEMBER, Currency.UAH, listOf(other), emptyList()).totalLimit)
    }

    @Test
    fun remainingGoesNegativeOverTheLimit() {
        val summary = summary(expense(1, transport, 650_00))
        val spending = summary.categories.first { it.category == transport }

        assertEquals(uah(-150_00), spending.remaining)
        assertTrue(spending.isOverLimit)
        assertFalse(summary.categories.first { it.category == other }.isOverLimit)
    }

    @Test
    fun expensesAreNewestFirst() {
        val summary = summary(
            expense(1, food, 1, LocalDate(2026, 12, 3)),
            expense(2, food, 1, LocalDate(2026, 12, 9)),
            expense(3, food, 1, LocalDate(2026, 12, 3)),
        )

        assertEquals(listOf(2L, 3L, 1L), summary.expenses.map { it.id.value })
    }

    @Test
    fun anExpenseOfAnUnknownCategoryIsABug() {
        assertFailsWith<IllegalArgumentException> {
            monthSummary(DECEMBER, Currency.UAH, listOf(food), listOf(expense(1, other, 1)))
        }
    }

    private fun summary(vararg expenses: BudgetExpense) =
        monthSummary(DECEMBER, Currency.UAH, listOf(food, transport, other), expenses.toList())

    private fun category(id: Long, limit: Long?) = BudgetCategory(
        id = CategoryId(id),
        name = "Category $id",
        preset = null,
        colorIndex = id.toInt(),
        monthlyLimit = limit?.let(::uah),
    )

    private fun expense(id: Long, category: BudgetCategory, minor: Long, date: LocalDate = LocalDate(2026, 12, 1)) =
        BudgetExpense(BudgetExpenseId(id), category.id, "Expense $id", uah(minor), date)

    private fun uah(minor: Long) = Money(minor, Currency.UAH)

    private companion object {
        val DECEMBER = YearMonth(2026, 12)
    }
}
