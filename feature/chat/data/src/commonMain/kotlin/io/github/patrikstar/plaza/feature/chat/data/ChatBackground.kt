package io.github.patrikstar.plaza.feature.chat.data

import io.github.patrikstar.plaza.core.network.CurrentUser
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Everything Chat does without a screen, for as long as the app lives (ADR-031, ADR-035): while somebody is signed in,
 * messages go out and come in; money cards follow their payments, whichever mini-app is open.
 */
internal class ChatBackground(
    private val currentUser: CurrentUser,
    private val outbox: OutboxSender,
    private val live: LiveUpdates,
    private val moneyCards: MoneyCards,
) {
    fun start(scope: CoroutineScope) {
        scope.launch {
            currentUser.id.collectLatest { userId ->
                if (userId == null) return@collectLatest
                coroutineScope {
                    launch { outbox.run() }
                    launch { live.run(userId) }
                }
            }
        }
        scope.launch { moneyCards.followMyPayments() }
        scope.launch { moneyCards.followReceived() }
    }
}
