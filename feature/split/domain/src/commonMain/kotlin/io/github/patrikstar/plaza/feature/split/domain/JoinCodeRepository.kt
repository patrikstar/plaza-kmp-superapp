package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.core.common.outcome.Outcome

/** QR codes of groups (ADR-053). Needs the server, like [MembershipRepository]. */
public interface JoinCodeRepository {
    /** A new one; earlier ones still work. */
    public suspend fun create(groupId: GroupId): Outcome<JoinCode>

    /** Ends all codes of the group. Only for its owner. */
    public suspend fun turnOff(groupId: GroupId): Outcome<Unit>

    /** Fails with [SplitErrorCodes.CODE_ENDED]. */
    public suspend fun open(code: JoinCode): Outcome<JoinOffer>

    /**
     * I am in the group afterwards, also when I was before. [name] is one of [JoinOffer.names], or `null` when I am none of them.
     * Fails with [SplitErrorCodes.CODE_ENDED], or with [SplitErrorCodes.MEMBER_TAKEN] when somebody else has just taken the name.
     */
    public suspend fun join(code: JoinCode, name: MemberId?): Outcome<GroupId>
}
