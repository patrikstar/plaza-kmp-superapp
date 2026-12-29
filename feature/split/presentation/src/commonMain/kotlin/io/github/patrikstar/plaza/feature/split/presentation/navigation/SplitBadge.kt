package io.github.patrikstar.plaza.feature.split.presentation.navigation

import io.github.patrikstar.plaza.core.navigation.MiniAppBadge
import io.github.patrikstar.plaza.feature.split.domain.MembershipRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** How many invitations wait for an answer: nothing else tells about them until there are notifications (ADR-053). */
internal class SplitBadge(repository: MembershipRepository) : MiniAppBadge {
    override val id: String = SplitMiniApp.id

    override val count: Flow<Int> = repository.observeInvitations().map { it.size }
}
