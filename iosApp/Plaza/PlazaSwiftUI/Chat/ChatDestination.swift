import Shared
import SwiftUI

/// Chat's `Route → View` mapping, exhaustive like `SplitDestination`.
struct ChatDestination: View {
    let route: any ChatRoute

    var body: some View {
        switch onEnum(of: route) {
        case .chats:
            ChatsView()
        case .newChat:
            NewChatView()
        case .conversation(let conversation):
            ConversationView(conversationId: conversation.conversationId)
        }
    }
}
