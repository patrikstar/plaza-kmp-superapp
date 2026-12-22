package io.github.patrikstar.plaza.feature.banking.data

import io.github.patrikstar.plaza.core.network.CurrentUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * What Banking does without a screen, for as long as the app lives: while somebody is signed in, the copy of their bank
 * follows the server, and paid debts get back to the mini-app that asked for them.
 */
internal class BankingBackground(
    private val currentUser: CurrentUser,
    private val sync: BankingSync,
    private val delivery: PaymentDelivery,
) {
    fun start(scope: CoroutineScope) {
        scope.launch {
            currentUser.id.collectLatest { userId -> if (userId != null) sync.run() }
        }
        scope.launch { delivery.run() }
    }
}
