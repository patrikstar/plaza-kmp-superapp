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
        )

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
    /** One of my groups is new, has changed or is gone: ask for [SplitApi.Groups]. */
    public const val CHANGED: String = """{"type":"split_changed"}"""
}

/** Values of `code` that only Split answers with. */
public object SplitApiErrorCodes {
    /** 403: only the group's owner may do it. */
    public const val NOT_OWNER: String = "split.not_owner"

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
