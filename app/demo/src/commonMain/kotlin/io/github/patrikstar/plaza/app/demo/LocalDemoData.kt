package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.core.common.outcome.getOrThrow
import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.feature.budget.domain.BudgetExpenseDraft
import io.github.patrikstar.plaza.feature.budget.domain.BudgetRepository
import io.github.patrikstar.plaza.feature.budget.domain.CategoryPreset
import io.github.patrikstar.plaza.feature.split.domain.ExpenseDraft
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.MemberId
import io.github.patrikstar.plaza.feature.split.domain.NewGroup
import io.github.patrikstar.plaza.feature.split.domain.Split
import io.github.patrikstar.plaza.shared.kernel.Currency
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.datetime.DateTimeUnit
import kotlinx.datetime.LocalDate
import kotlinx.datetime.minus

/** Split and Budget have no server yet: their part of the demo is written into the empty database. */
public class LocalDemoData(
    private val groups: GroupRepository,
    private val budget: BudgetRepository,
    private val today: Today,
) {
    /** Throws when something can't be written. */
    public suspend fun fill() {
        demoGroups.forEach { fill(it) }
        fillBudget()
    }

    private suspend fun fill(group: DemoGroup) {
        val id = groups.createGroup(NewGroup(group.name, group.currency, group.friends)).getOrThrow()
        val members = groups.observeGroupDetails(id).filterNotNull().first().members
        val byName: Map<String, MemberId> = members.associate { (if (it.isMe) ME else it.name) to it.id }
        for (expense in group.expenses) {
            val draft = ExpenseDraft(
                title = expense.title,
                amount = Money(expense.amountMinor, group.currency),
                paidBy = byName.getValue(expense.paidBy),
                split = Split.Equal(members.map { it.id }),
            )
            groups.addExpense(id, draft).getOrThrow()
        }
    }

    private suspend fun fillBudget() {
        // The budget and its categories are made when somebody first asks for them.
        val categories = budget.observeCategories().first { it.isNotEmpty() }.associateBy { it.preset }
        val currency = budget.observeCurrency().first()
        val thisMonth = today()
        for (item in demoBudget) {
            val category = categories[item.category] ?: continue
            budget.updateCategory(category.id, category.name, money(item.limit, currency)).getOrThrow()
            for ((title, amount, daysAgo) in item.expenses) {
                budget.addExpense(
                    BudgetExpenseDraft(category.id, title, money(amount, currency), thisMonth.inThisMonth(daysAgo)),
                ).getOrThrow()
            }
        }
    }

    /** Whole [hryvnias], or about as much in another currency. */
    private fun money(hryvnias: Long, currency: Currency): Money =
        Money(if (currency == Currency.UAH) hryvnias * MINOR else hryvnias * MINOR / HRYVNIAS_IN_OTHERS, currency)

    /** The month that Budget opens on is never empty, not even on its first days. */
    private fun LocalDate.inThisMonth(daysAgo: Int): LocalDate =
        minus(minOf(daysAgo, day - 1), DateTimeUnit.DAY)

    private companion object {
        const val MINOR = 100
        const val HRYVNIAS_IN_OTHERS = 50
    }
}

private const val ME = ""

private class DemoGroup(
    val name: String,
    val currency: Currency,
    val friends: List<String>,
    val expenses: List<DemoExpense>,
)

private class DemoExpense(val title: String, val amountMinor: Long, val paidBy: String)

/** Oldest expense first: each one is added as the newest. */
private val demoGroups = listOf(
    DemoGroup(
        name = "Flat on Franka Street",
        currency = Currency.UAH,
        friends = listOf("Kateryna"),
        expenses = listOf(
            DemoExpense("Internet", 350_00, paidBy = "Kateryna"),
            DemoExpense("Cleaning supplies", 486_50, paidBy = ME),
            DemoExpense("Electricity", 1_240_00, paidBy = "Kateryna"),
        ),
    ),
    DemoGroup(
        name = "Weekend in Vienna",
        currency = Currency.EUR,
        friends = listOf("Marta", "Danylo"),
        expenses = listOf(
            DemoExpense("Train tickets", 174_00, paidBy = ME),
            DemoExpense("Apartment", 312_00, paidBy = "Marta"),
            DemoExpense("Dinner at the market", 86_40, paidBy = "Danylo"),
            DemoExpense("Museum tickets", 54_00, paidBy = ME),
        ),
    ),
)

/** Amounts in whole hryvnias. */
private class DemoBudgetItem(
    val category: CategoryPreset,
    val limit: Long,
    val expenses: List<Triple<String, Long, Int>>,
)

private val demoBudget = listOf(
    DemoBudgetItem(
        CategoryPreset.Groceries,
        limit = 9_000,
        listOf(Triple("Farmers’ market", 1_150, 1), Triple("Weekly shopping", 2_340, 4), Triple("Bakery", 210, 6)),
    ),
    DemoBudgetItem(
        CategoryPreset.Dining,
        limit = 3_500,
        listOf(Triple("Ramen with Marta", 640, 2), Triple("Coffee beans", 480, 9)),
    ),
    DemoBudgetItem(CategoryPreset.Transport, limit = 1_500, listOf(Triple("Monthly pass", 980, 12))),
    DemoBudgetItem(CategoryPreset.Housing, limit = 14_000, listOf(Triple("Rent", 12_500, 15))),
    DemoBudgetItem(CategoryPreset.Health, limit = 2_000, listOf(Triple("Dentist", 2_200, 8))),
    DemoBudgetItem(CategoryPreset.Entertainment, limit = 1_500, listOf(Triple("Concert", 850, 3))),
)
