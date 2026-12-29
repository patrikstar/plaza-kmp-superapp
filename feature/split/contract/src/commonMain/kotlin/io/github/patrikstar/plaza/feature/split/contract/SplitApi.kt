package io.github.patrikstar.plaza.feature.split.contract

import io.ktor.resources.Resource

/**
 * Groups that share expenses (ADR-053); every route needs an access token. A group that the caller isn't in doesn't exist
 * for them: 404.
 *
 * Every change to a group gives it a higher `version`. An app keeps the version it has seen and asks only for what came
 * after it ([Group.Changes]); [SplitSignal.CHANGED] tells it when to ask.
 *
 * The app makes every id, a UUID, and any write can be repeated after a lost answer: the second one changes nothing. An id
 * that something else already has is a version conflict.
 */
@Resource("/v1/split")
public class SplitApi {

    /** `GET` → [GroupsResponse]: all of mine. */
    @Resource("groups")
    public class Groups(public val parent: SplitApi = SplitApi())

    /** `GET` → [InvitationsResponse]: the groups that I am asked to join. */
    @Resource("invitations")
    public class Invitations(public val parent: SplitApi = SplitApi())

    /** `DELETE` → 204: I don't want to join. 404 when it was answered or taken back already. */
    @Resource("invitations/{id}")
    public class Invitation(public val id: String, public val parent: SplitApi = SplitApi()) {

        /** `PUT` → 204: I am a member now. 404 as for the parent. */
        @Resource("accepted")
        public class Accepted(public val parent: Invitation)
    }

    /**
     * `POST` [JoinCodeRequest] → [JoinCodeResponse]: what the QR code of a group leads to. The code is in the body, because
     * addresses end up in logs. Few tries in a while, together with [JoinedGroups].
     */
    @Resource("codes/opened")
    public class OpenedCodes(public val parent: SplitApi = SplitApi())

    /** `POST` [JoinGroupRequest] → [JoinedGroupResponse]: I am a member now, or was one already. */
    @Resource("codes/joined")
    public class JoinedGroups(public val parent: SplitApi = SplitApi())

    /** `PUT` [GroupRequest] → 204: makes a group. I am its first member and its owner. */
    @Resource("groups/{id}")
    public class Group(public val id: String, public val parent: SplitApi = SplitApi()) {

        /** `GET` → [GroupChangesResponse]: what changed after version [after], in the order it changed. */
        @Resource("changes")
        public class Changes(public val parent: Group, public val after: Long)

        /**
         * - `PUT` [MemberRequest] → 204: adds a name. Two members may have the same one: both could be added offline.
         * - `DELETE` → 204: the owner removes somebody, who stays in the expenses.
         *
         * @property shares for `DELETE`: what happens to theirs, one of [RemovedShares].
         */
        @Resource("members/{memberId}")
        public class Member(
            public val parent: Group,
            public val memberId: String,
            public val shares: String? = null,
        ) {
            /**
             * - `PUT` [InvitationRequest] → 204: asks somebody with an account to become this member, who is only a name so far.
             *   Few tries in a while, because the answer tells whether an email has an account.
             * - `DELETE` → 204: takes it back. Only who invited them, or the owner.
             */
            @Resource("invitation")
            public class Invitation(public val parent: Member)
        }

        /**
         * - `POST` → [NewJoinCodeResponse]: a new code for a QR code; anybody who has it can join for 24 hours. Earlier ones
         *   still work.
         * - `DELETE` → 204: the owner ends all of them. Removing somebody with an account does so, too.
         */
        @Resource("codes")
        public class Codes(public val parent: Group)

        /** `DELETE` → 204: I leave, and my shares stay. The group is gone for me, and for good when nobody else has an account. */
        @Resource("me")
        public class Me(public val parent: Group)

        /**
         * - `PUT` [ExpenseRequest] → 204: adds an expense, or replaces it as a whole. The last one to arrive wins; one that is
         *   deleted stays deleted.
         * - `DELETE` → 204.
         */
        @Resource("expenses/{expenseId}")
        public class Expense(public val parent: Group, public val expenseId: String)

        /**
         * - `PUT` [SettlementRequest] → 204: one member has paid another. It can't be changed afterwards.
         * - `DELETE` → 204, unless it was paid through the bank: [SplitApiErrorCodes.SETTLEMENT_PAID_BY_BANK].
         */
        @Resource("settlements/{settlementId}")
        public class Settlement(public val parent: Group, public val settlementId: String)
    }
}

/** Text frames the server sends through the live connection (ADR-035) that belong to Split. */
public object SplitSignal {
    /** One of my groups or invitations is new, has changed or is gone: ask for [SplitApi.Groups] and [SplitApi.Invitations]. */
    public const val CHANGED: String = """{"type":"split_changed"}"""
}

/** Values of `code` that only Split answers with. */
public object SplitApiErrorCodes {
    /** 403: only the group's owner may do it. */
    public const val NOT_OWNER: String = "split.not_owner"

    /** 404: no account has this email. */
    public const val PERSON_NOT_FOUND: String = "split.person_not_found"

    /** 409: the person with this email is in the group, or invited to it as another member. */
    public const val PERSON_IN_GROUP: String = "split.person_in_group"

    /** 404: there is no such code, or it has expired or was turned off. */
    public const val CODE_ENDED: String = "split.code.ended"

    /** 409: this member has an account, was invited or is removed. */
    public const val MEMBER_TAKEN: String = "split.member.taken"

    /** 409: removing myself is leaving, which is something else. */
    public const val MEMBER_IS_ME: String = "split.member.is_me"

    /** 409: the group has [SplitRules.MAX_MEMBERS]. */
    public const val GROUP_FULL: String = "split.group.full"

    /** 409: another expense of mine is made from this bank payment (ADR-054). */
    public const val BANK_PAYMENT_USED: String = "split.expense.bank_payment_used"

    /** 409: the money has really moved. */
    public const val SETTLEMENT_PAID_BY_BANK: String = "split.settlement.paid_by_bank"
}

/** What the server accepts. */
public object SplitRules {
    /** Of a group and of a member, after trimming. */
    public const val MAX_NAME_LENGTH: Int = 40
    public const val MAX_TITLE_LENGTH: Int = 60

    /** Ten million in the major unit. Exact amounts are weights when a member is taken out, and those have a limit. */
    public const val MAX_AMOUNT_MINOR: Long = 1_000_000_000

    /** Removed ones included. */
    public const val MAX_MEMBERS: Int = 100
    public const val MAX_SHARES: Long = 1_000

    /** 100 %. */
    public const val FULL_BASIS_POINTS: Long = 10_000

    /** ISO 4217 codes. */
    public val CURRENCIES: List<String> = listOf("UAH", "EUR", "USD")
}
