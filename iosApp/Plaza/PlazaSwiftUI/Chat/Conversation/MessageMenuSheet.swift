import PlazaDesignSystem
import Shared
import SwiftUI

/// What a long press on a message opens. A sheet and not the system's context menu: that one can't show a row of reactions.
struct MessageMenuSheet: ViewModifier {
    let menu: MessageMenu?
    let send: (any ConversationIntent) -> Void

    /// Sent once the sheet is gone: iOS can't show the question about deleting while it is still closing.
    @State private var choice: (any ConversationIntent)?

    func body(content: Content) -> some View {
        content.sheet(
            item: Binding(
                get: { menu.map(OpenMenu.init) },
                set: { if $0 == nil, menu != nil { send(ConversationIntentMessageMenuDismissed.shared) } }
            ),
            onDismiss: {
                if let choice { send(choice) }
                choice = nil
            },
            content: { open in
                MenuContent(menu: open.menu) { intent in
                    choice = intent
                    send(ConversationIntentMessageMenuDismissed.shared)
                }
                .presentationDetents([.height(open.height)])
                .presentationDragIndicator(.visible)
            }
        )
    }

    private struct OpenMenu: Identifiable {
        let menu: MessageMenu
        var id: String { menu.message.id }

        var height: CGFloat {
            let actionCount = (menu.message.canReply ? 1 : 0) + (menu.message.canChange ? 2 : 0)
            return CGFloat(actionCount) * 52 + (menu.reactions.isEmpty ? 0 : 64) + 48
        }
    }
}

private struct MenuContent: View {
    let menu: MessageMenu
    let choose: (any ConversationIntent) -> Void

    var body: some View {
        let message = menu.message
        ScrollView {
            VStack(spacing: 0) {
                if !menu.reactions.isEmpty {
                    HStack {
                        ForEach(menu.reactions, id: \.emoji) { choice in
                            reactionButton(choice).frame(maxWidth: .infinity)
                        }
                    }
                    .padding(.vertical, PlazaSpacing.xs)
                }
                if message.canReply {
                    action("Reply", systemImage: "arrowshape.turn.up.left", ConversationIntentReplyClicked(message: message))
                }
                if message.canChange {
                    action("Edit", systemImage: "pencil", ConversationIntentEditClicked(message: message))
                    action(
                        "Delete", systemImage: "trash", ConversationIntentDeleteClicked(messageId: message.id),
                        color: .plazaAmountNegative
                    )
                }
            }
            .padding(.horizontal, PlazaSpacing.md)
            .padding(.top, PlazaSpacing.lg)
        }
        .scrollBounceBehavior(.basedOnSize)
        .background(Color.plazaBgCanvas.ignoresSafeArea())
    }

    private func reactionButton(_ choice: ReactionChoice) -> some View {
        Button { choose(ConversationIntentReactionClicked(message: menu.message, emoji: choice.emoji)) } label: {
            Text(verbatim: choice.emoji)
                .font(.title)
                .frame(width: 48, height: 48)
                .background(choice.isMine ? Color.plazaBorderSubtle : .clear, in: Circle())
        }
        .buttonStyle(.plain)
        .accessibilityLabel(choice.isMine ? Text("Remove your reaction \(choice.emoji)") : Text("React with \(choice.emoji)"))
    }

    private func action(
        _ title: LocalizedStringKey,
        systemImage: String,
        _ intent: any ConversationIntent,
        color: Color = .plazaTextPrimary
    ) -> some View {
        Button { choose(intent) } label: {
            Label(title, systemImage: systemImage)
                .plazaTextStyle(.body)
                .foregroundStyle(color)
                .frame(maxWidth: .infinity, minHeight: 52, alignment: .leading)
                .contentShape(Rectangle())
        }
        .buttonStyle(.plain)
    }
}
