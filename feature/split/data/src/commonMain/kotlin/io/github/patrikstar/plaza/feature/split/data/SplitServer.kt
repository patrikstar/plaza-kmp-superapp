package io.github.patrikstar.plaza.feature.split.data

import io.github.patrikstar.plaza.core.common.outcome.Outcome
import io.github.patrikstar.plaza.core.network.LiveConnection
import io.github.patrikstar.plaza.core.network.ServerClient
import io.github.patrikstar.plaza.core.network.listenFor
import io.github.patrikstar.plaza.core.network.networkCall
import io.github.patrikstar.plaza.feature.split.contract.ExpenseRequest
import io.github.patrikstar.plaza.feature.split.contract.GroupChangesResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupRequest
import io.github.patrikstar.plaza.feature.split.contract.GroupVersionResponse
import io.github.patrikstar.plaza.feature.split.contract.GroupsResponse
import io.github.patrikstar.plaza.feature.split.contract.InvitationRequest
import io.github.patrikstar.plaza.feature.split.contract.InvitationResponse
import io.github.patrikstar.plaza.feature.split.contract.InvitationsResponse
import io.github.patrikstar.plaza.feature.split.contract.JoinCodeRequest
import io.github.patrikstar.plaza.feature.split.contract.JoinCodeResponse
import io.github.patrikstar.plaza.feature.split.contract.JoinGroupRequest
import io.github.patrikstar.plaza.feature.split.contract.JoinedGroupResponse
import io.github.patrikstar.plaza.feature.split.contract.MemberRequest
import io.github.patrikstar.plaza.feature.split.contract.NewJoinCodeResponse
import io.github.patrikstar.plaza.feature.split.contract.SettlementRequest
import io.github.patrikstar.plaza.feature.split.contract.SplitApi
import io.github.patrikstar.plaza.feature.split.contract.SplitSignal
import io.ktor.client.call.body
import io.ktor.client.plugins.resources.delete
import io.ktor.client.plugins.resources.get
import io.ktor.client.plugins.resources.post
import io.ktor.client.plugins.resources.put
import io.ktor.client.request.setBody

/** Groups on the server (ADR-053), as the signed-in user. */
internal interface SplitServer {
    /** All of mine, the newest first. */
    suspend fun groups(): Outcome<List<GroupVersionResponse>>

    suspend fun changes(groupId: String, after: Long): Outcome<GroupChangesResponse>

    /** Sending the same change again changes nothing more: the answer to the first try may have been lost. */
    suspend fun send(change: OutgoingChange): Outcome<Unit>

    /** Of others to me, the newest first. */
    suspend fun invitations(): Outcome<List<InvitationResponse>>

    suspend fun accept(invitationId: String): Outcome<Unit>

    suspend fun decline(invitationId: String): Outcome<Unit>

    suspend fun invite(groupId: String, memberId: String, email: String): Outcome<Unit>

    suspend fun withdraw(groupId: String, memberId: String): Outcome<Unit>

    suspend fun leave(groupId: String): Outcome<Unit>

    suspend fun createCode(groupId: String): Outcome<String>

    suspend fun turnCodesOff(groupId: String): Outcome<Unit>

    suspend fun openCode(code: String): Outcome<JoinCodeResponse>

    /** The id of the group. */
    suspend fun join(request: JoinGroupRequest): Outcome<String>

    /**
     * Calls [onChange] whenever one of mine, or an invitation, may have changed, first of all when the connection opens. Throws when it can't
     * be opened, or is lost.
     */
    suspend fun listen(onChange: suspend () -> Unit)
}

/** What I did, for the server. */
internal sealed interface OutgoingChange {
    val groupId: String

    data class Group(override val groupId: String, val request: GroupRequest) : OutgoingChange

    data class Member(override val groupId: String, val id: String, val request: MemberRequest) : OutgoingChange

    /** @property shares one of `RemovedShares`. */
    data class RemovedMember(override val groupId: String, val id: String, val shares: String) : OutgoingChange

    data class Expense(override val groupId: String, val id: String, val request: ExpenseRequest) : OutgoingChange

    /** Also of an expense that the server may never have got. */
    data class DeletedExpense(override val groupId: String, val id: String) : OutgoingChange

    data class Settlement(override val groupId: String, val id: String, val request: SettlementRequest) : OutgoingChange

    /** As [DeletedExpense]. */
    data class DeletedSettlement(override val groupId: String, val id: String) : OutgoingChange
}

internal class KtorSplitServer(
    private val client: ServerClient,
    private val live: LiveConnection,
) : SplitServer {
    private val http get() = client.http

    override suspend fun groups(): Outcome<List<GroupVersionResponse>> =
        networkCall { http.get(SplitApi.Groups()).body<GroupsResponse>().groups }

    override suspend fun changes(groupId: String, after: Long): Outcome<GroupChangesResponse> =
        networkCall { http.get(SplitApi.Group.Changes(SplitApi.Group(groupId), after)).body() }

    override suspend fun send(change: OutgoingChange): Outcome<Unit> = networkCall {
        val group = SplitApi.Group(change.groupId)
        when (change) {
            is OutgoingChange.Group -> http.put(group) { setBody(change.request) }
            is OutgoingChange.Member -> http.put(SplitApi.Group.Member(group, change.id)) { setBody(change.request) }
            is OutgoingChange.RemovedMember -> http.delete(SplitApi.Group.Member(group, change.id, change.shares))
            is OutgoingChange.Expense -> http.put(SplitApi.Group.Expense(group, change.id)) { setBody(change.request) }
            is OutgoingChange.DeletedExpense -> http.delete(SplitApi.Group.Expense(group, change.id))
            is OutgoingChange.Settlement ->
                http.put(SplitApi.Group.Settlement(group, change.id)) { setBody(change.request) }
            is OutgoingChange.DeletedSettlement -> http.delete(SplitApi.Group.Settlement(group, change.id))
        }
    }

    override suspend fun invitations(): Outcome<List<InvitationResponse>> =
        networkCall { http.get(SplitApi.Invitations()).body<InvitationsResponse>().invitations }

    override suspend fun accept(invitationId: String): Outcome<Unit> =
        networkCall { http.put(SplitApi.Invitation.Accepted(SplitApi.Invitation(invitationId))) }

    override suspend fun decline(invitationId: String): Outcome<Unit> =
        networkCall { http.delete(SplitApi.Invitation(invitationId)) }

    override suspend fun invite(groupId: String, memberId: String, email: String): Outcome<Unit> =
        networkCall { http.put(invitationOf(groupId, memberId)) { setBody(InvitationRequest(email)) } }

    override suspend fun withdraw(groupId: String, memberId: String): Outcome<Unit> =
        networkCall { http.delete(invitationOf(groupId, memberId)) }

    override suspend fun leave(groupId: String): Outcome<Unit> =
        networkCall { http.delete(SplitApi.Group.Me(SplitApi.Group(groupId))) }

    override suspend fun createCode(groupId: String): Outcome<String> =
        networkCall { http.post(SplitApi.Group.Codes(SplitApi.Group(groupId))).body<NewJoinCodeResponse>().code }

    override suspend fun turnCodesOff(groupId: String): Outcome<Unit> =
        networkCall { http.delete(SplitApi.Group.Codes(SplitApi.Group(groupId))) }

    override suspend fun openCode(code: String): Outcome<JoinCodeResponse> =
        networkCall { http.post(SplitApi.OpenedCodes()) { setBody(JoinCodeRequest(code)) }.body() }

    override suspend fun join(request: JoinGroupRequest): Outcome<String> =
        networkCall { http.post(SplitApi.JoinedGroups()) { setBody(request) }.body<JoinedGroupResponse>().groupId }

    private fun invitationOf(groupId: String, memberId: String) =
        SplitApi.Group.Member.Invitation(SplitApi.Group.Member(SplitApi.Group(groupId), memberId))

    override suspend fun listen(onChange: suspend () -> Unit) = live.listenFor(SplitSignal.CHANGED, onChange)
}
