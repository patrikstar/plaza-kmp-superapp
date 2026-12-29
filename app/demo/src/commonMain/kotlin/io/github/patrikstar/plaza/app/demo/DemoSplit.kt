package io.github.patrikstar.plaza.app.demo

import io.github.patrikstar.plaza.feature.split.contract.ExpenseRequest
import io.github.patrikstar.plaza.feature.split.contract.ExpenseResponse
import io.github.patrikstar.plaza.feature.split.contract.FreeNameResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupChangesResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupRequest
import io.github.patrikstar.plaza.feature.split.contract.GroupResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupVersionResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupsResponse
import io.github.patrikstar.plaza.feature.split.contract.InvitationResponse
import io.github.patrikstar.plaza.feature.split.contract.InvitationsResponse
import io.github.patrikstar.plaza.feature.split.contract.JoinCodeRequest
import io.github.patrikstar.plaza.feature.split.contract.JoinCodeResponse
import io.github.patrikstar.plaza.feature.split.contract.JoinGroupRequest
import io.github.patrikstar.plaza.feature.split.contract.JoinedGroupResponse
import io.github.patrikstar.plaza.feature.split.contract.MemberRequest
import io.github.patrikstar.plaza.feature.split.contract.MemberResponse
import io.github.patrikstar.plaza.feature.split.contract.NewJoinCodeResponse
import io.github.patrikstar.plaza.feature.split.contract.ParticipantDto
import io.github.patrikstar.plaza.feature.split.contract.RemovedShares
import io.github.patrikstar.plaza.feature.split.contract.SettlementRequest
import io.github.patrikstar.plaza.feature.split.contract.SettlementResponse
import io.github.patrikstar.plaza.feature.split.contract.SplitDto
import io.github.patrikstar.plaza.feature.split.contract.SplitKinds
import io.github.patrikstar.plaza.feature.split.contract.SplitSignal
import io.github.patrikstar.plaza.shared.kernel.redistribute
import io.github.patrikstar.plaza.shared.kernel.remainderIndex
import io.ktor.http.HttpMethod
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid
import kotlinx.coroutines.delay

/** The demo user's groups, as in `server/split` (ADR-053). Friends don't change anything, but whoever is invited joins. */
internal class DemoSplit(private val happen: Happen) {
    /** The newest last. */
    private val groups = demoGroups().associateByTo(LinkedHashMap()) { it.id }

    /** Groups the demo user is asked to join, by the invitation's id. */
    private val invitations = mutableMapOf("demo-invitation" to skiTrip())

    /** The demo user's groups, by the codes shown for them. */
    private val codes = mutableMapOf<String, DemoGroup>()

    /** Where a scanned code leads that was shown on another phone. */
    private val scannedGroup = boardGames()

    fun answer(request: DemoRequest): DemoAnswer = when (request.path.getOrNull(GROUP - 1)) {
        "invitations" -> answerInvitation(request)
        "codes" -> answerCode(request)
        else -> answerGroup(request)
    }

    private fun answerCode(request: DemoRequest): DemoAnswer {
        if (request.path.getOrNull(GROUP) == "opened") {
            val group = codes[request.read(JoinCodeRequest.serializer()).code] ?: scannedGroup
            return DemoAnswer.ok(JoinCodeResponse.serializer(), group.toOffer(isMember = group.id in groups))
        }
        val joining = request.read(JoinGroupRequest.serializer())
        val group = codes[joining.code] ?: scannedGroup
        if (group.id !in groups) {
            group.enter(joining.memberId)
            groups[group.id] = group
            tellTheApp()
        }
        return DemoAnswer.ok(JoinedGroupResponse.serializer(), JoinedGroupResponse(group.id))
    }

    private fun turnCodesOff(group: DemoGroup): DemoAnswer {
        codes.values.removeAll { it === group }
        return DemoAnswer.done
    }

    /** One of the names in the group belongs to somebody who scans the code a little later. */
    private fun showCode(group: DemoGroup): DemoAnswer {
        val code = Uuid.random().toString()
        codes[code] = group
        happen {
            delay(JOINING_TIME)
            step {
                if (code in codes) group.joinWithCode()
                SplitSignal.CHANGED
            }
        }
        return DemoAnswer.ok(NewJoinCodeResponse.serializer(), NewJoinCodeResponse(code))
    }

    private fun answerInvitation(request: DemoRequest): DemoAnswer {
        val id = request.path.getOrNull(GROUP)
            ?: return DemoAnswer.ok(
                InvitationsResponse.serializer(),
                InvitationsResponse(invitations.map { (id, group) -> group.toInvitation(id) }),
            )
        val group = invitations.remove(id) ?: return DemoAnswer.notFound
        if (request.method == HttpMethod.Put) groups[group.id] = group
        return tellTheApp()
    }

    private fun answerGroup(request: DemoRequest): DemoAnswer {
        val id = request.path.getOrNull(GROUP)
            ?: return DemoAnswer.ok(
                GroupsResponse.serializer(),
                GroupsResponse(groups.values.reversed().map { GroupVersionResponse(it.id, it.version) }),
            )
        if (request.path.size == GROUP + 1 && request.method == HttpMethod.Put) {
            groups.getOrPut(id) { DemoGroup(id, request.read(GroupRequest.serializer())) }
            return tellTheApp()
        }
        val group = groups[id] ?: return DemoAnswer.notFound
        val itemId = request.path.getOrNull(GROUP + 2).orEmpty()
        val isDeletion = request.method == HttpMethod.Delete
        when (request.path.getOrNull(GROUP + 1)) {
            "changes" -> return DemoAnswer.ok(
                GroupChangesResponse.serializer(),
                group.changes(after = request.query["after"]?.toLong() ?: 0),
            )
            "me" -> groups.remove(id)
            "codes" -> return if (isDeletion) turnCodesOff(group) else showCode(group)
            "members" -> if (request.path.getOrNull(GROUP + 3) == "invitation") {
                if (isDeletion) group.setInvited(itemId, false) else invite(group, itemId)
            } else if (isDeletion) {
                group.removeMember(itemId, isRedistributed = request.query["shares"] == RemovedShares.REDISTRIBUTE)
            } else {
                group.addMember(itemId, request.read(MemberRequest.serializer()).name)
            }
            "expenses" -> if (isDeletion) {
                group.deleteExpense(itemId)
            } else {
                group.putExpense(itemId, request.read(ExpenseRequest.serializer()))
            }
            "settlements" -> if (isDeletion) {
                group.deleteSettlement(itemId)
            } else {
                group.addSettlement(itemId, request.read(SettlementRequest.serializer()))
            }
            else -> return DemoAnswer.notFound
        }
        return tellTheApp()
    }

    /** Whatever the email is: whoever has it joins a little later. */
    private fun invite(group: DemoGroup, memberId: String) {
        group.setInvited(memberId, true)
        happen {
            delay(JOINING_TIME)
            step {
                group.join(memberId)
                SplitSignal.CHANGED
            }
        }
    }

    private fun tellTheApp(): DemoAnswer {
        happen { step { SplitSignal.CHANGED } }
        return DemoAnswer.done
    }

    private companion object {
        /** In `v1/split/groups/{id}/…`. */
        const val GROUP = 3
        val JOINING_TIME = 4.seconds
    }
}

/** The app's forms have already checked every request. */
private class DemoGroup(
    val id: String,
    request: GroupRequest,
    ownerId: String = request.myMemberId,
    myName: String = DEMO_NAME,
) {
    var version = 1L
        private set
    private var group = GroupResponse(
        id = id,
        name = request.name,
        currency = request.currency,
        ownerId = ownerId,
        myMemberId = request.myMemberId,
        members = listOf(MemberResponse(request.myMemberId, myName, hasAccount = true, isRemoved = false)),
    )

    /** `null`: deleted. */
    private class Changed<T>(val version: Long, val value: T?)

    private val expenses = LinkedHashMap<String, Changed<ExpenseResponse>>()
    private val settlements = LinkedHashMap<String, Changed<SettlementResponse>>()

    fun changes(after: Long) = GroupChangesResponse(
        group = group,
        expenses = expenses.values.filter { it.version > after }.mapNotNull { it.value },
        deletedExpenses = expenses.filterValues { it.version > after && it.value == null }.keys.toList(),
        settlements = settlements.values.filter { it.version > after }.mapNotNull { it.value },
        deletedSettlements = settlements.filterValues { it.version > after && it.value == null }.keys.toList(),
        upTo = version,
        hasMore = false,
    )

    fun toInvitation(invitationId: String) = InvitationResponse(
        id = invitationId,
        groupName = group.name,
        invitedBy = group.members.first { it.id == group.ownerId }.name,
        memberCount = group.members.size,
    )

    private val freeNames get() = group.members.filter { !it.hasAccount && !it.isRemoved }

    /** Whether the group is seen as the demo user sees it, or used to. */
    private val isDemoUserKnown get() = group.members.any { it.id == group.myMemberId && it.name == DEMO_NAME }

    fun toOffer(isMember: Boolean) = JoinCodeResponse(
        groupName = group.name,
        invitedBy = group.members.first { it.id == group.ownerId }.name,
        memberCount = group.members.count { !it.isRemoved },
        names = if (isDemoUserKnown) emptyList() else freeNames.map { FreeNameResponse(it.id, it.name) },
        isMember = isMember,
    )

    /** The demo user joins as [memberId], or as somebody new; whoever comes back is who they were. */
    fun enter(memberId: String?) {
        if (isDemoUserKnown) return
        val me = MemberResponse(memberId ?: "$id-new", DEMO_NAME, hasAccount = true, isRemoved = false)
        version++
        val isNew = group.members.none { it.id == me.id }
        val members = if (isNew) group.members + me else group.members.map { if (it.id == me.id) me else it }
        group = group.copy(myMemberId = me.id, members = members)
    }

    fun joinWithCode() {
        val name = freeNames.firstOrNull() ?: return
        changeMember(name.id) { copy(hasAccount = true, invitedBy = null) }
    }

    fun setInvited(memberId: String, isInvited: Boolean) =
        changeMember(memberId) { copy(invitedBy = if (isInvited) group.myMemberId else null) }

    /** Unless the invitation was taken back, or they were removed meanwhile. */
    fun join(memberId: String) = changeMember(memberId) {
        if (invitedBy == null || isRemoved) this else copy(hasAccount = true, invitedBy = null)
    }

    private fun changeMember(memberId: String, change: MemberResponse.() -> MemberResponse) {
        version++
        group = group.copy(members = group.members.map { if (it.id == memberId) it.change() else it })
    }

    fun addMember(memberId: String, name: String, hasAccount: Boolean = false) {
        if (group.members.any { it.id == memberId }) return
        version++
        group =
            group.copy(members = group.members + MemberResponse(memberId, name, hasAccount, isRemoved = false))
    }

    fun removeMember(memberId: String, isRedistributed: Boolean) {
        changeMember(memberId) { copy(isRemoved = true, invitedBy = null) }
        if (!isRedistributed) return
        expenses.values.mapNotNull { it.value }.forEach { expense ->
            val split = expense.split.without(memberId, expense.paidBy)
            if (split != expense.split) expenses[expense.id] = Changed(version, expense.copy(split = split))
        }
    }

    fun putExpense(expenseId: String, request: ExpenseRequest) {
        val stored = expenses[expenseId]
        val isDeleted = stored != null && stored.value == null
        if (isDeleted) return
        val old = stored?.value
        val expense = ExpenseResponse(
            id = expenseId,
            title = request.title,
            amountMinor = request.amountMinor,
            paidBy = request.paidBy,
            split = request.split,
            position = old?.position ?: (expenses.size + 1L),
            bankPaymentId = if (old == null) request.bankPaymentId else old.bankPaymentId,
            changedBy = if (old == null) null else group.myMemberId,
        )
        expenses[expenseId] = Changed(++version, expense)
    }

    fun deleteExpense(expenseId: String) {
        expenses[expenseId] = Changed(++version, null)
    }

    fun addSettlement(settlementId: String, request: SettlementRequest) {
        if (settlementId in settlements) return
        val settlement = SettlementResponse(
            id = settlementId,
            from = request.from,
            to = request.to,
            amountMinor = request.amountMinor,
            isBankPayment = request.isBankPayment,
            position = settlements.size + 1L,
        )
        settlements[settlementId] = Changed(++version, settlement)
    }

    fun deleteSettlement(settlementId: String) {
        settlements[settlementId] = Changed(++version, null)
    }
}

/** As the server and the app do it (ADR-019). */
private fun SplitDto.without(memberId: String, payer: String): SplitDto {
    val others = participants.filter { it.memberId != memberId }
    if (others.isEmpty() || others.size == participants.size) return this
    if (kind != SplitKinds.EXACT && kind != SplitKinds.PERCENT) return copy(participants = others)
    val parts = redistribute(
        parts = participants.map { checkNotNull(it.value) },
        removed = participants.indexOfFirst { it.memberId == memberId },
        remainderTo = remainderIndex(others.map { it.memberId }, payer),
    )
    return copy(participants = others.zip(parts) { participant, part -> participant.copy(value = part) })
}

private const val DEMO_NAME = "Olena Koval"

private class DemoExpense(val title: String, val amountMinor: Long, val paidBy: String)

/** Oldest first, also the expenses. */
private fun demoGroups() = listOf(
    demoGroup(
        id = "demo-flat",
        name = "Flat on Franka Street",
        currency = "UAH",
        friends = listOf("Kateryna"),
        DemoExpense("Internet", 350_00, paidBy = "Kateryna"),
        DemoExpense("Cleaning supplies", 486_50, paidBy = DEMO_NAME),
        DemoExpense("Electricity", 1_240_00, paidBy = "Kateryna"),
    ),
    demoGroup(
        id = "demo-vienna",
        name = "Weekend in Vienna",
        currency = "EUR",
        friends = listOf("Marta", "Danylo"),
        DemoExpense("Train tickets", 174_00, paidBy = DEMO_NAME),
        DemoExpense("Apartment", 312_00, paidBy = "Marta"),
        DemoExpense("Dinner at the market", 86_40, paidBy = "Danylo"),
        DemoExpense("Museum tickets", 54_00, paidBy = DEMO_NAME),
    ),
)

/** The demo user isn't in it yet. */
private fun skiTrip() = demoGroup(
    id = "demo-ski",
    name = "Ski trip to Bukovel",
    currency = "UAH",
    friends = listOf("Andrii", "Sofiia", "Maksym"),
    DemoExpense("Chalet, 3 nights", 9_600_00, paidBy = "Andrii"),
    DemoExpense("Ski passes", 6_400_00, paidBy = "Sofiia"),
    owner = "Andrii",
)

/** As its owner sees it: the demo user isn't in it yet, and may be one of the friends. */
private fun boardGames() = demoGroup(
    id = "demo-games",
    name = "Board games on Fridays",
    currency = "UAH",
    friends = listOf("Nadia", "Olenka"),
    DemoExpense("Catan", 1_450_00, paidBy = "Ihor"),
    DemoExpense("Pizza", 620_00, paidBy = "Nadia"),
    me = "Ihor",
)

/** Everybody shares every expense equally. An [owner] other than [me] has an account. */
private fun demoGroup(
    id: String,
    name: String,
    currency: String,
    friends: List<String>,
    vararg expenses: DemoExpense,
    me: String = DEMO_NAME,
    owner: String = me,
): DemoGroup {
    fun memberId(name: String) = "$id-${name.substringBefore(' ').lowercase()}"
    val group = DemoGroup(id, GroupRequest(name, currency, myMemberId = memberId(me)), memberId(owner), myName = me)
    friends.forEach { group.addMember(memberId(it), it, hasAccount = it == owner) }
    val everybody = (listOf(me) + friends).map { ParticipantDto(memberId(it)) }
    expenses.forEachIndexed { index, expense ->
        val expenseId = "$id-expense-${index + 1}"
        val split = SplitDto(SplitKinds.EQUAL, everybody)
        group.putExpense(
            expenseId,
            ExpenseRequest(changeId = expenseId, expense.title, expense.amountMinor, memberId(expense.paidBy), split),
        )
    }
    return group
}
