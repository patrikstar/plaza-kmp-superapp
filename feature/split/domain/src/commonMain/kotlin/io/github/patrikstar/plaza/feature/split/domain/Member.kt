package io.github.patrikstar.plaza.feature.split.domain

public data class MemberId(val value: String)

/** @property isMe the current user: the name is still stored (others see it), the UI shows a localized "You". */
public data class Member(
    val id: MemberId,
    val name: String,
    val isMe: Boolean,
)
