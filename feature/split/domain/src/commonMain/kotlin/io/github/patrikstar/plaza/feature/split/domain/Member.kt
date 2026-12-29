package io.github.patrikstar.plaza.feature.split.domain

public data class MemberId(val value: String)

/**
 * @property isMe the current user: the name is still stored (others see it), the UI shows a localized "You".
 * @property isRemoved removed from the group (ADR-020): kept, because their expenses, settlements and balance stay;
 * not offered for new expenses and not counted as a member.
 * @property hasAccount somebody who sees the group in their own Plaza; otherwise only a name (ADR-053).
 * @property isOwner may remove the others.
 * @property invitedBy who has asked somebody to become this member, until it is answered.
 */
public data class Member(
    val id: MemberId,
    val name: String,
    val isMe: Boolean,
    val isRemoved: Boolean = false,
    val hasAccount: Boolean = false,
    val isOwner: Boolean = false,
    val invitedBy: MemberId? = null,
)
