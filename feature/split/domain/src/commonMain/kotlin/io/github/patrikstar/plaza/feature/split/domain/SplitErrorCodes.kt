package io.github.patrikstar.plaza.feature.split.domain

/** Split's ADR-009 codes: the app's own, then the server's. A missing group is `CommonErrorCodes.NOT_FOUND`. */
public object SplitErrorCodes {
    /** Removing myself is leaving ([MembershipRepository.leave]). */
    public const val MEMBER_IS_ME: String = "split.member.is_me"

    /** One payment of the bank is one expense (ADR-054). */
    public const val PAYMENT_ALREADY_SPLIT: String = "split.payment.already_split"

    /** Nobody has an account with this email. */
    public const val PERSON_NOT_FOUND: String = "split.person_not_found"

    /** The person with this email is in the group already, or invited. */
    public const val PERSON_IN_GROUP: String = "split.person_in_group"

    /** Somebody else is this member, or was invited to be. */
    public const val MEMBER_TAKEN: String = "split.member.taken"

    /** A QR code that has expired, was turned off or never existed. */
    public const val CODE_ENDED: String = "split.code.ended"
}
