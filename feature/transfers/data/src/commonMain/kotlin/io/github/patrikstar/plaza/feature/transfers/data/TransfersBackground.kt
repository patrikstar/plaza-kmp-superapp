package io.github.patrikstar.plaza.feature.transfers.data

import io.github.patrikstar.plaza.core.network.CurrentUser
import io.github.patrikstar.plaza.core.network.whileSignedIn
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * What transfers do without a screen, for as long as the app lives: while somebody is signed in, the copy of their
 * transfers follows the server, and completed payments get back to the mini-app that asked for them.
 */
internal class TransfersBackground(
    private val currentUser: CurrentUser,
    private val sync: TransfersSync,
    private val delivery: PaymentDelivery,
) {
    fun start(scope: CoroutineScope) {
        scope.launch { currentUser.whileSignedIn { sync.run() } }
        scope.launch { delivery.run() }
    }
}
