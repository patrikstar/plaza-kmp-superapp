package io.github.patrikstar.plaza.feature.subscriptions.data

import io.github.patrikstar.plaza.core.network.CurrentUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Keeps the subscriptions as the server has them while somebody is signed in, without a screen. */
internal class SubscriptionsBackground(
    private val currentUser: CurrentUser,
    private val repository: ServerSubscriptionsRepository,
) {
    fun start(scope: CoroutineScope) {
        scope.launch {
            currentUser.id.collectLatest { userId -> if (userId != null) repository.run() }
        }
    }
}
