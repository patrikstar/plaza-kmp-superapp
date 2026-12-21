package io.github.patrikstar.plaza.feature.chat.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Everything Chat does without a screen, for as long as the app lives (ADR-031): messages go out and come in, and
 * Split's groups get their chats, money cards follow their payments, whichever mini-app is open.
 */
internal class ChatBackground(
    private val outbox: OutboxSender,
    private val receiver: EventReceiver,
    private val groupChats: SplitGroupChats,
    private val moneyCards: MoneyCards,
) {
    fun start(scope: CoroutineScope) {
        scope.launch { outbox.run() }
        scope.launch { receiver.run() }
        scope.launch { receiver.forgetTypingWhenDisconnected() }
        scope.launch { groupChats.run() }
        scope.launch { moneyCards.followMyPayments() }
        scope.launch { moneyCards.followReceived() }
    }
}
