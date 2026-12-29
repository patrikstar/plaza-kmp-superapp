package io.github.patrikstar.plaza.server.split

import io.github.patrikstar.plaza.feature.split.contract.InvitationRequest
import io.github.patrikstar.plaza.feature.split.contract.JoinCodeRequest
import io.github.patrikstar.plaza.feature.split.contract.JoinGroupRequest
import io.github.patrikstar.plaza.feature.split.contract.SplitApi
import io.github.patrikstar.plaza.server.common.ACCESS_TOKEN
import io.github.patrikstar.plaza.server.common.limitPerPerson
import io.github.patrikstar.plaza.server.common.signedInUser
import io.ktor.http.HttpStatusCode
import io.ktor.server.auth.authenticate
import io.ktor.server.plugins.ratelimit.RateLimitConfig
import io.ktor.server.plugins.ratelimit.RateLimitName
import io.ktor.server.plugins.ratelimit.rateLimit
import io.ktor.server.request.receive
import io.ktor.server.resources.delete
import io.ktor.server.resources.get
import io.ktor.server.resources.post
import io.ktor.server.resources.put
import io.ktor.server.response.respond
import io.ktor.server.routing.Route

internal fun Route.splitRoutes(split: SplitService) {
    authenticate(ACCESS_TOKEN) {
        get<SplitApi.Groups> { call.respond(split.groups(call.signedInUser().id)) }
        put<SplitApi.Group> {
            split.createGroup(call.signedInUser().id, it.id, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        get<SplitApi.Group.Changes> {
            call.respond(split.changes(call.signedInUser().id, it.parent.id, it.after))
        }
        put<SplitApi.Group.Member> {
            split.addMember(call.signedInUser().id, it.parent.id, it.memberId, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        delete<SplitApi.Group.Member> {
            split.removeMember(call.signedInUser().id, it.parent.id, it.memberId, it.shares)
            call.respond(HttpStatusCode.NoContent)
        }
        rateLimit(INVITE_LIMIT) {
            put<SplitApi.Group.Member.Invitation> {
                val member = it.parent
                val email = call.receive<InvitationRequest>().email
                split.invite(call.signedInUser().id, member.parent.id, member.memberId, email)
                call.respond(HttpStatusCode.NoContent)
            }
        }
        delete<SplitApi.Group.Member.Invitation> {
            split.withdrawInvitation(call.signedInUser().id, it.parent.parent.id, it.parent.memberId)
            call.respond(HttpStatusCode.NoContent)
        }
        post<SplitApi.Group.Codes> {
            call.respond(split.createCode(call.signedInUser().id, it.parent.id))
        }
        delete<SplitApi.Group.Codes> {
            split.turnCodesOff(call.signedInUser().id, it.parent.id)
            call.respond(HttpStatusCode.NoContent)
        }
        rateLimit(CODE_LIMIT) {
            post<SplitApi.OpenedCodes> {
                call.respond(split.openCode(call.signedInUser().id, call.receive<JoinCodeRequest>().code))
            }
            post<SplitApi.JoinedGroups> {
                val request = call.receive<JoinGroupRequest>()
                call.respond(split.joinWithCode(call.signedInUser().id, request.code, request.memberId))
            }
        }
        delete<SplitApi.Group.Me> {
            split.leave(call.signedInUser().id, it.parent.id)
            call.respond(HttpStatusCode.NoContent)
        }
        get<SplitApi.Invitations> { call.respond(split.invitations(call.signedInUser().id)) }
        put<SplitApi.Invitation.Accepted> {
            split.accept(call.signedInUser().id, it.parent.id)
            call.respond(HttpStatusCode.NoContent)
        }
        delete<SplitApi.Invitation> {
            split.decline(call.signedInUser().id, it.id)
            call.respond(HttpStatusCode.NoContent)
        }
        put<SplitApi.Group.Expense> {
            split.putExpense(call.signedInUser().id, it.parent.id, it.expenseId, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        delete<SplitApi.Group.Expense> {
            split.deleteExpense(call.signedInUser().id, it.parent.id, it.expenseId)
            call.respond(HttpStatusCode.NoContent)
        }
        put<SplitApi.Group.Settlement> {
            split.addSettlement(call.signedInUser().id, it.parent.id, it.settlementId, call.receive())
            call.respond(HttpStatusCode.NoContent)
        }
        delete<SplitApi.Group.Settlement> {
            split.deleteSettlement(call.signedInUser().id, it.parent.id, it.settlementId)
            call.respond(HttpStatusCode.NoContent)
        }
    }
}

/**
 * Inviting tells whether an email has an account: nobody may go through a list of them, nor through the codes of groups
 * (ADR-053).
 */
fun RateLimitConfig.splitLimits() {
    limitPerPerson(INVITE_LIMIT, INVITATIONS_PER_PERIOD)
    limitPerPerson(CODE_LIMIT, CODE_REQUESTS_PER_PERIOD)
}

private val INVITE_LIMIT = RateLimitName("split-invite")
private const val INVITATIONS_PER_PERIOD = 20
private val CODE_LIMIT = RateLimitName("split-code")
private const val CODE_REQUESTS_PER_PERIOD = 20
