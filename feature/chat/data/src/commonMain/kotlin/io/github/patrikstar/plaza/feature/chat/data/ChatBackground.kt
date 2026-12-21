package io.github.patrikstar.plaza.feature.chat.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Everything Chat does without a screen, for as long as the app lives (ADR-031): messages go out and come in, and
 * Split's groups get their chats, whichever mini-app is open.
 */
internal class ChatBackground(
    private val outbox: OutboxSender,
    private val receiver: EventReceiver,
    private val groupChats: SplitGroupChats,
) {
    fun start(scope: CoroutineScope) {
        scope.launch { outbox.run() }
        scope.launch { receiver.run() }
        scope.launch { receiver.forgetTypingWhenDisconnected() }
        scope.launch { groupChats.run() }
    }
}
