package io.github.patrikstar.plaza.feature.split.domain

public data class MemberId(val value: String)

/**
 * @property isMe the current user: the name is still stored (others see it), the UI shows a localized "You".
 * @property isRemoved removed from the group (ADR-020): kept, because their expenses, settlements and balance stay;
 * not offered for new expenses and not counted as a member.
 */
public data class Member(
    val id: MemberId,
    val name: String,
    val isMe: Boolean,
    val isRemoved: Boolean = false,
)
