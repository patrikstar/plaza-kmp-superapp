package io.github.patrikstar.plaza.feature.marketplace.data

import io.github.patrikstar.plaza.core.network.CurrentUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/** Keeps my orders and listings as the server has them while somebody is signed in, without a screen. */
internal class MarketplaceBackground(
    private val currentUser: CurrentUser,
    private val repository: ServerMarketplaceRepository,
) {
    fun start(scope: CoroutineScope) {
        scope.launch {
            currentUser.id.collectLatest { userId -> if (userId != null) repository.run() }
        }
    }
}
