package io.github.patrikstar.plaza.feature.split.domain

import io.github.patrikstar.plaza.shared.kernel.Currency

/**
 * A group the user is about to create: no id yet. The current user joins it automatically, so
 * [otherMemberNames] lists only the others (it may be empty: friends can be added later).
 */
public data class NewGroup(
    val name: String,
    val currency: Currency,
    val otherMemberNames: List<String>,
) {
    init {
        require(name.isNotBlank()) { "A group needs a name" }
        require(otherMemberNames.none { it.isBlank() }) { "A member needs a name" }
    }
}
