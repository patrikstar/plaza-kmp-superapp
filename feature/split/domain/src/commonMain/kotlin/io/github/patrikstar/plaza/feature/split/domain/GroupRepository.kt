package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.shared.kernel.Money
import kotlinx.coroutines.flow.Flow

/**
 * Source of groups for the current user. A change is made on this device at once and sent to the server when it can be
 * reached (ADR-053), so nothing here waits for the network, except for the first list after a sign-in.
 *
 * Observed as a Flow (not a one-shot `suspend fun`): the list changes when an expense is added on this
 * device, when sync brings server data, or when the cache is refreshed — the UI just follows.
 */
public interface GroupRepository {
    public fun observeGroups(): Flow<List<Group>>

    /**
     * Sends what waits here and brings what is new, groups and invitations. It also happens by itself; this one tells
     * whether it worked.
     */
    public suspend fun refresh(): Outcome<Unit>

    /**
     * One group with members and expenses. Emits `null` when there is no such group (deleted on another device,
     * or a stale deep link) — the screen shows the blocking "not found" dialog (ADR-017).
     */
    public fun observeGroupDetails(id: GroupId): Flow<GroupDetails?>

    /**
     * Adds [expense] as the group's newest expense. Observers of the group (its details and the groups list) get
     * the new expense and the recomputed balance.
     *
     * Fails (never throws) when the group doesn't exist or the expense doesn't fit it (payer / participants not
     * members, another currency), with an ADR-009 code in the [Outcome.Failure]; with
     * [SplitErrorCodes.PAYMENT_ALREADY_SPLIT] when its bank payment is an expense already, in any group.
     */
    public suspend fun addExpense(groupId: GroupId, expense: ExpenseDraft): Outcome<Unit>

    /**
     * Replaces the expense's title, amount, payer and split, keeping its id and place in the list. Payer and
     * participants must still be in the group, unless they already were in this expense (editing an old expense
     * keeps a removed member). Fails with `NOT_FOUND` when the group or the expense is gone.
     */
    public suspend fun updateExpense(groupId: GroupId, expenseId: ExpenseId, expense: ExpenseDraft): Outcome<Unit>

    /** Deletes the expense; balances are recomputed. Deleting an expense that is already gone succeeds. */
    public suspend fun deleteExpense(groupId: GroupId, expenseId: ExpenseId): Outcome<Unit>

    /** Creates a group with the current user as its first member and returns its id. */
    public suspend fun createGroup(group: NewGroup): Outcome<GroupId>

    /** Adds a member called [name] (not blank) to the group: only a name, until somebody is invited to be them. */
    public suspend fun addMember(groupId: GroupId, name: String): Outcome<MemberId>

    /**
     * Removes a member from the group ([Member.isRemoved]), which only its owner may do; [removal] says what happens to their shares. Removing
     * myself fails with [SplitErrorCodes.MEMBER_IS_ME]; removing a removed member again changes nothing.
     */
    public suspend fun removeMember(groupId: GroupId, memberId: MemberId, removal: MemberRemoval): Outcome<Unit>

    /**
     * Records that [from] paid [to] [amount] (simulated: no money moves, ADR-020) as the group's newest settlement;
     * balances are recomputed. Removed members can still settle. Paying more than owed is allowed: the balance flips.
     */
    public suspend fun settleUp(groupId: GroupId, from: MemberId, to: MemberId, amount: Money): Outcome<Unit>

    /**
     * Like [settleUp], under a known [id]: recording the same [id] again changes nothing. For a debt paid through
     * Banking (ADR-030), which may report the same payment twice.
     */
    public suspend fun settleUp(
        id: SettlementId,
        groupId: GroupId,
        from: MemberId,
        to: MemberId,
        amount: Money,
    ): Outcome<Unit>

    /** Deletes a recorded payment, unless the bank made it. Deleting one that is already gone succeeds. */
    public suspend fun deleteSettlement(groupId: GroupId, settlementId: SettlementId): Outcome<Unit>

    /** What the user has to hear about, until [forgetLostChanges]; `null`: nothing was lost. */
    public fun observeLostChanges(): Flow<LostChanges?>

    public fun forgetLostChanges()
}
