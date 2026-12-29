package io.github.patrikstar.plaza.feature.split.domain

/** What the server accepts (ADR-053): checked while typing, because an offline change is sent much later. */
public object ExpenseLimits {
    /** Ten million in the major unit; also of a settlement. */
    public const val MAX_AMOUNT_MINOR: Long = 1_000_000_000
}
