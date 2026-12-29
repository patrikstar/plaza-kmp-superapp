package io.github.patrikstar.plaza.feature.split.domain

/**
 * Something I did in a group and that will never reach the others (ADR-053): the server refused it, or I am not in the
 * group any more.
 *
 * @property isGroupGone the group has disappeared from this device, too. Otherwise it is as the server has it.
 */
public data class LostChanges(val groupId: GroupId, val groupName: String, val isGroupGone: Boolean)
