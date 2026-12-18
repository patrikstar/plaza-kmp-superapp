package io.github.patrikstar.plaza.feature.split.presentation.testing

import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.presentation.format.MoneyFormatter
import io.github.patrikstar.plaza.feature.split.domain.Group
import io.github.patrikstar.plaza.feature.split.domain.GroupDetails
import io.github.patrikstar.plaza.feature.split.domain.GroupId
import io.github.patrikstar.plaza.feature.split.domain.GroupRepository
import io.github.patrikstar.plaza.feature.split.domain.NewExpense
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

/** A fake, not a mock: real behavior (streams), controlled by the test. */
internal class FakeGroupRepository : GroupRepository {
    private val groups = MutableSharedFlow<List<Group>>(replay = 1)
    private val details = MutableSharedFlow<List<GroupDetails>>(replay = 1)

    /** While set, collecting `observeGroups` fails. Checked on every collection, so a retry sees the current value. */
    var observeGroupsError: Exception? = null

    override fun observeGroups(): Flow<List<Group>> = flow {
        observeGroupsError?.let { throw it }
        emitAll(groups)
    }

    /** While set, collecting `observeGroupDetails` fails. Checked on every collection, like [observeGroupsError]. */
    var observeDetailsError: Exception? = null

    override fun observeGroupDetails(id: GroupId): Flow<GroupDetails?> = flow {
        observeDetailsError?.let { throw it }
        emitAll(details.map { all -> all.firstOrNull { it.group.id == id } })
    }

    /** Every `addExpense` call, in order. */
    val addedExpenses = mutableListOf<Pair<GroupId, NewExpense>>()

    /** Set to make the next `addExpense` calls fail with this error's code. */
    var addExpenseError: AppError? = null

    override suspend fun addExpense(groupId: GroupId, expense: NewExpense): Outcome<Unit> {
        addExpenseError?.let { return Outcome.Failure(it) }
        addedExpenses += groupId to expense
        return Outcome.Success(Unit)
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
