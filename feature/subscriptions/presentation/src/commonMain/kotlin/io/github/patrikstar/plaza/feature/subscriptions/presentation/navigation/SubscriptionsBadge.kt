package io.github.patrikstar.plaza.feature.subscriptions.presentation.navigation

import io.github.patrikstar.plaza.core.common.time.Today
import io.github.patrikstar.plaza.core.navigation.MiniAppBadge
import io.github.patrikstar.plaza.feature.subscriptions.domain.SubscriptionsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.datetime.daysUntil

/** How many subscriptions are paid today or tomorrow, or couldn't be: the only reminder until there are notifications (ADR-052). */
internal class SubscriptionsBadge(repository: SubscriptionsRepository, today: Today) : MiniAppBadge {
    override val id: String = SubscriptionsMiniApp.ID

    override val count: Flow<Int> = repository.observeKnown().map { subscriptions ->
        val day = today()
        subscriptions.count { day.daysUntil(it.nextOn) <= 1 || it.problemOn(day) != null }
    }
}
