package io.github.patrikstar.plaza.feature.split.domain

public data class InvitationId(val value: String)

/**
 * Somebody asks me to join their group (ADR-053). Its expenses are for members only.
 *
 * @property invitedBy a name.
 */
public data class Invitation(
    val id: InvitationId,
    val groupName: String,
    val invitedBy: String,
    val memberCount: Int,
)
