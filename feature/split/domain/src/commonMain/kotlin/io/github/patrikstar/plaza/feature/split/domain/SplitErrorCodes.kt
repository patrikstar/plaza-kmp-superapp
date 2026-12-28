package io.github.patrikstar.plaza.feature.split.domain

/**
 * Split's ADR-009 codes the client needs before `feature/split/contract` exists; they move there (same values) with
 * the first server contract. A missing group is `CommonErrorCodes.NOT_FOUND`.
 */
public object SplitErrorCodes {
    /** Removing myself would mean leaving the group, which is not a feature yet. */
    public const val MEMBER_IS_ME: String = "split.member.is_me"

    /** One payment of the bank is one expense (ADR-054). */
    public const val PAYMENT_ALREADY_SPLIT: String = "split.payment.already_split"
}
