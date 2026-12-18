package io.github.patrikstar.plaza.feature.split.domain

/** What happens to a removed member's part of the group's expenses (ADR-020). Either way they stay in history. */
public enum class MemberRemoval {
    /** Their shares stay: their balance is unchanged and can still be settled. */
    KeepShares,

    /**
     * Their share of every expense they take part in is split among the other participants of that expense. Expenses
     * they paid stay paid by them, and an expense where they are the only participant is unchanged.
     */
    RedistributeShares,
}
