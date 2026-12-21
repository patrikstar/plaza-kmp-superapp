package io.github.patrikstar.plaza.feature.split.api

import kotlinx.coroutines.flow.Flow

/** Split's groups with who is in them, as other mini-apps see them (ADR-031): Chat gives every group a chat. */
public fun interface SplitMembersSource {
    /** Every group, in Split's order. */
    public fun observeGroupMembers(): Flow<List<SplitGroupMembers>>
}

/** [members]: everyone but me, removed ones included ([SplitGroupMember.isRemoved]). */
public data class SplitGroupMembers(
    val groupId: String,
    val groupName: String,
    val members: List<SplitGroupMember>,
)

/** [id] is the same in every group for a person Split knows to be the same. */
public data class SplitGroupMember(
    val id: String,
    val name: String,
    val isRemoved: Boolean,
)
