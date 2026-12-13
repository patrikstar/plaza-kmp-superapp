package io.github.patrikstar.plaza.feature.split.domain

public data class MemberId(val value: String)

/**
 * A person in a group.
 *
 * @property isMe the current user. The name of "me" is still stored (other members see it), but the UI shows a
 * localized "You" instead.
 */
public data class Member(
    val id: MemberId,
    val name: String,
    val isMe: Boolean,
)
