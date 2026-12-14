package io.github.patrikstar.plaza.feature.split.presentation.testing

import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.NewExpense
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** A fake, not a mock: real behavior (streams), controlled by the test. */
internal class FakeGroupRepository : GroupRepository {
    private val groups = MutableSharedFlow<List<Group>>(replay = 1)
    private val details = MutableSharedFlow<List<GroupDetails>>(replay = 1)

    override fun observeGroups(): Flow<List<Group>> = groups

    /** Set to make the next `observeGroupDetails` flows fail. */
    var observeDetailsError: Exception? = null

    override fun observeGroupDetails(id: GroupId): Flow<GroupDetails?> =
        observeDetailsError?.let { error -> flow { throw error } }
            ?: details.map { all -> all.firstOrNull { it.group.id == id } }

    /** Every `addExpense` call, in order. */
    val addedExpenses = mutableListOf<Pair<GroupId, NewExpense>>()

    /** Set to make the next `addExpense` calls fail. */
    var addExpenseError: Exception? = null

    override suspend fun addExpense(groupId: GroupId, expense: NewExpense) {
        addExpenseError?.let { throw it }
        addedExpenses += groupId to expense
    }

    suspend fun emit(vararg items: Group) = groups.emit(items.toList())

    suspend fun emitDetails(vararg items: GroupDetails) = details.emit(items.toList())
}

/** Stable, locale-independent output so assertions don't depend on the machine's locale data. */
internal object FakeMoneyFormatter : MoneyFormatter {
    override fun formatAbsolute(money: Money): String {
        val minor = money.amountMinor
        return "${money.currency.code} ${if (minor < 0) -minor else minor}"
    }
}
