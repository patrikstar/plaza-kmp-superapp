package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.app.database.PlazaDatabase
import io.github.patrikstar.plaza.core.common.error.AppError
import io.github.patrikstar.plaza.core.common.error.ClientErrorCodes
import io.github.patrikstar.plaza.core.common.error.CommonErrorCodes
import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.database.transactions
import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.feature.split.contract.ExpenseResponse
import io.github.patrikstar.plaza.feature.split.contract.FreeNameResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupChangesResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupVersionResponse
import io.github.patrikstar.plaza.feature.split.contract.InvitationResponse
import io.github.patrikstar.plaza.feature.split.contract.JoinCodeResponse
import io.github.patrikstar.plaza.feature.split.contract.JoinGroupRequest
import io.github.patrikstar.plaza.feature.split.contract.MemberResponse
import io.github.patrikstar.plaza.feature.split.contract.ParticipantDto
import io.github.patrikstar.plaza.feature.split.contract.SettlementResponse
import io.github.patrikstar.plaza.feature.split.contract.SplitDto
import io.github.patrikstar.plaza.feature.split.contract.SplitKinds
import io.github.patrikstar.plaza.feature.split.domain.SplitErrorCodes
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.MutableStateFlow

/** Keeps groups and versions like the real one (`server/split`), as far as the app can tell. */
internal class FakeSplitServer : SplitServer {
    /** Every change that got here, also a refused one. */
    val received = mutableListOf<OutgoingChange>()

    /** Refuses a change. */
    var errorFor: (OutgoingChange) -> AppError? = { null }

    /** Refuses everything. */
    var error: AppError? = null

    /** The server takes the change, but its answer gets lost. */
    var losesAnswers = false

    /** Called while the changes of a group are on their way. */
    var onChanges: suspend () -> Unit = {}

    /** The `after` of every request for changes. */
    val askedAfter = mutableListOf<Long>()
    var pageSize = 100

    class Group(var response: GroupResponse, var version: Long = 1) {
        /** By id, with the version of the last change; `null`: deleted. */
        val expenses = LinkedHashMap<String, Pair<Long, ExpenseResponse?>>()
        val settlements = LinkedHashMap<String, Pair<Long, SettlementResponse?>>()
    }

    /** The newest last. */
    val groups = LinkedHashMap<String, Group>()

    /** Somebody has a group with me and Olena in it. */
    fun addGroup(id: String): Group {
        val members = listOf("$id-me" to "Me", "$id-olena" to "Olena").map { (memberId, name) ->
            MemberResponse(memberId, name, hasAccount = true, isRemoved = false)
        }
        return Group(GroupResponse(id, "Trip", "EUR", "$id-olena", "$id-me", members)).also { groups[id] = it }
    }

    /** Olena adds an expense that both share, or changes one. */
    fun putExpense(groupId: String, id: String, title: String, bankPaymentId: String? = null) {
        val split = SplitDto(SplitKinds.EQUAL, listOf(ParticipantDto("$groupId-me"), ParticipantDto("$groupId-olena")))
        put(groups.getValue(groupId), id, title, 10_00, "$groupId-olena", split, bankPaymentId)
    }

    fun deleteExpense(groupId: String, id: String) {
        val group = groups.getValue(groupId)
        group.expenses[id] = ++group.version to null
    }

    private fun put(
        group: Group,
        id: String,
        title: String,
        amountMinor: Long,
        paidBy: String,
        split: SplitDto,
        bankPaymentId: String?,
    ) {
        val old = group.expenses[id]?.second
        val position = old?.position ?: (group.expenses.size + 1L)
        group.expenses[id] = ++group.version to
            ExpenseResponse(id, title, amountMinor, paidBy, split, position, bankPaymentId = bankPaymentId)
    }

    override suspend fun groups(): Outcome<List<GroupVersionResponse>> = answer {
        groups.values.reversed().map { GroupVersionResponse(it.response.id, it.version) }
    }

    override suspend fun changes(groupId: String, after: Long): Outcome<GroupChangesResponse> {
        askedAfter += after
        val group = groups[groupId] ?: return Outcome.Failure(AppError(CommonErrorCodes.NOT_FOUND))
        val result = answer {
            val expenses = group.expenses.filterValues { it.first > after }.entries.sortedBy { it.value.first }
            val page = expenses.take(pageSize)
            val hasMore = page.size < expenses.size
            val upTo = if (hasMore) page.last().value.first else group.version
            GroupChangesResponse(
                group = group.response,
                expenses = page.mapNotNull { it.value.second },
                deletedExpenses = page.filter { it.value.second == null }.map { it.key },
                settlements = group.settlements.values.filter { it.first in after + 1..upTo }.mapNotNull { it.second },
                deletedSettlements = group.settlements
                    .filterValues { it.first in after + 1..upTo && it.second == null }.keys.toList(),
                upTo = upTo,
                hasMore = hasMore,
            )
        }
        onChanges()
        return result
    }

    override suspend fun send(change: OutgoingChange): Outcome<Unit> {
        error?.let { return Outcome.Failure(it) }
        received += change
        errorFor(change)?.let { return Outcome.Failure(it) }
        if (change !is OutgoingChange.Group && change.groupId !in groups) {
            return Outcome.Failure(AppError(CommonErrorCodes.NOT_FOUND))
        }
        take(change)
        return if (losesAnswers) Outcome.Failure(offline) else Outcome.Success(Unit)
    }

    private fun take(change: OutgoingChange) {
        if (change is OutgoingChange.Group) {
            val request = change.request
            val me = MemberResponse(request.myMemberId, "Dmytro", hasAccount = true, isRemoved = false)
            groups.getOrPut(change.groupId) {
                Group(GroupResponse(change.groupId, request.name, request.currency, me.id, me.id, listOf(me)))
            }
            return
        }
        val group = groups.getValue(change.groupId)
        when (change) {
            is OutgoingChange.Group -> Unit
            is OutgoingChange.Member -> group.changeMembers {
                if (any { it.id == change.id }) {
                    this
                } else {
                    this + MemberResponse(change.id, change.request.name, hasAccount = false, isRemoved = false)
                }
            }
            is OutgoingChange.RemovedMember ->
                group.changeMembers { map { if (it.id == change.id) it.copy(isRemoved = true) else it } }
            is OutgoingChange.Expense -> with(change.request) {
                put(group, change.id, title, amountMinor, paidBy, split, bankPaymentId)
            }
            is OutgoingChange.DeletedExpense -> group.expenses[change.id] = ++group.version to null
            is OutgoingChange.DeletedSettlement -> group.settlements[change.id] = ++group.version to null
            is OutgoingChange.Settlement -> with(change.request) {
                val position = group.settlements.size + 1L
                group.settlements[change.id] = ++group.version to
                    SettlementResponse(change.id, from, to, amountMinor, isBankPayment, position)
            }
        }
    }

    private fun Group.changeMembers(change: List<MemberResponse>.() -> List<MemberResponse>) {
        version++
        response = response.copy(members = response.members.change())
    }

    val waiting = mutableListOf<InvitationResponse>()

    /** What was asked for besides changes. */
    val requests = mutableListOf<String>()

    /** Refuses such a request. */
    var requestError: AppError? = null

    override suspend fun invitations(): Outcome<List<InvitationResponse>> = answer { waiting.toList() }

    override suspend fun accept(invitationId: String): Outcome<Unit> = request("accept $invitationId") {
        waiting.removeAll { it.id == invitationId }
        addGroup(invitationId)
    }

    override suspend fun decline(invitationId: String): Outcome<Unit> = request("decline $invitationId") {
        waiting.removeAll { it.id == invitationId }
    }

    override suspend fun invite(groupId: String, memberId: String, email: String): Outcome<Unit> =
        request("invite $memberId $email") {
            setInviter(groupId, memberId, groups.getValue(groupId).response.myMemberId)
        }

    override suspend fun withdraw(groupId: String, memberId: String): Outcome<Unit> =
        request("withdraw $memberId") { setInviter(groupId, memberId, null) }

    override suspend fun leave(groupId: String): Outcome<Unit> = request("leave $groupId") { groups.remove(groupId) }

    /** The groups that codes lead to. */
    val codes = mutableMapOf<String, String>()

    override suspend fun createCode(groupId: String): Outcome<String> = answer {
        "code-${codes.size + 1}".also { codes[it] = groups.getValue(groupId).response.id }
    }

    override suspend fun turnCodesOff(groupId: String): Outcome<Unit> =
        request("turn codes off $groupId") { codes.values.removeAll { it == groupId } }

    override suspend fun openCode(code: String): Outcome<JoinCodeResponse> {
        val groupId = codes[code] ?: return Outcome.Failure(AppError(SplitErrorCodes.CODE_ENDED))
        val names = listOf(FreeNameResponse("$groupId-me", "D."))
        return answer { JoinCodeResponse("Trip", "Olena", 2, names, isMember = groupId in groups) }
    }

    override suspend fun join(request: JoinGroupRequest): Outcome<String> {
        val groupId = codes[request.code] ?: return Outcome.Failure(AppError(SplitErrorCodes.CODE_ENDED))
        requests += "join as ${request.memberId}"
        return answer {
            if (groupId !in groups) addGroup(groupId)
            groupId
        }
    }

    private fun setInviter(groupId: String, memberId: String, inviter: String?) =
        groups.getValue(groupId).changeMembers { map { if (it.id == memberId) it.copy(invitedBy = inviter) else it } }

    private fun request(what: String, take: () -> Unit): Outcome<Unit> {
        requests += what
        return requestError?.let { Outcome.Failure(it) } ?: answer(take)
    }

    override suspend fun listen(onChange: suspend () -> Unit) {
        onChange()
        awaitCancellation()
    }

    private fun <T> answer(value: () -> T): Outcome<T> = error?.let { Outcome.Failure(it) } ?: Outcome.Success(value())

    companion object {
        const val ME = "dmytro"
    }
}

internal val offline = AppError(ClientErrorCodes.NO_CONNECTION)

internal class FakeCurrentUser : CurrentUser {
    override val id = MutableStateFlow<String?>(FakeSplitServer.ME)
}

/** For tests of the database alone. */
internal fun PlazaDatabase.splitSync(server: SplitServer = FakeSplitServer()) =
    SplitSync(splitDao(), transactions(), server, FakeCurrentUser())
