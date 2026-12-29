import PlazaDesignSystem
import Shared
import SwiftUI

typealias ChatsModel = KotlinScreenModel<ChatsUiState, any ChatsIntent, any ChatsEffect>

/// The Chat tab: my conversations (ADR-031) — the twin of Compose `ChatsRoute`.
struct ChatsView: View {
    @State private var model: ChatsModel?

    var body: some View {
        ChatsScreen(
            state: model?.state ?? ChatsUiState(isLoading: true, chats: [], isOnline: true),
            contentError: model?.overlays.contentError,
            onRetry: { model?.retryContent() },
            refresh: model?.pullToRefresh,
            send: { model?.send($0) }
        )
        .plazaOverlays(
            model?.overlays ?? .empty,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .task {
            let model = model ?? ChatsModel { ViewModels.shared.chats(store: $0) }
            self.model = model
            await model.observe()
        }
    }
}

struct ChatsScreen: View {
    let state: ChatsUiState
    var contentError: ContentError?
    var onRetry: () -> Void = {}
    var refresh: PullToRefresh?
    let send: (any ChatsIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Chats"))
            .toolbar {
                if !state.isLoading {
                    ToolbarItem(placement: .primaryAction) {
                        Button("New chat", systemImage: "plus") { send(ChatsIntentNewChatClicked.shared) }
                    }
                }
            }
    }

    @ViewBuilder
    private var content: some View {
        if let contentError {
            ContentErrorView(error: contentError, onRetry: onRetry)
        } else if state.isLoading {
            ProgressView("Loading your chats")
        } else if state.isEmpty {
            ContentUnavailableView(
                "No chats yet",
                systemImage: "bubble.left.and.bubble.right",
                description: Text("Add someone by their email and write to them: your chats appear here.")
            )
            .plazaPullable()
            .plazaRefreshable(refresh)
        } else {
            List {
                Section {
                    ForEach(state.chats, id: \.id) { chat in
                        Button { send(ChatsIntentChatClicked(id: chat.id)) } label: { ChatRow(chat: chat) }
                    }
                } header: {
                    if !state.isOnline {
                        Text("No connection. Messages can’t be sent right now.").textCase(nil)
                    }
                }
                .plazaRowBackground()
            }
            .plazaListStyle()
            .plazaRefreshable(refresh)
        }
    }
}

private struct ChatRow: View {
    let chat: ChatItem

    var body: some View {
        HStack(spacing: PlazaSpacing.sm) {
            InitialAvatar(name: chat.title, size: 44)
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                Text(verbatim: chat.title)
                    .plazaTextStyle(.rowTitle)
                    .foregroundStyle(Color.plazaTextPrimary)
                Text(verbatim: preview)
                    .plazaTextStyle(.caption)
                    .foregroundStyle(Color.plazaTextSecondary)
            }
            .lineLimit(1)
            .alignmentGuide(.listRowSeparatorLeading) { $0[.leading] }
            Spacer(minLength: PlazaSpacing.xs)
            VStack(alignment: .trailing, spacing: PlazaSpacing.xxs) {
                if let message = chat.lastMessage { timeAndStatus(of: message) }
                if chat.unreadCount > 0 { unreadBadge }
            }
        }
        .contentShape(Rectangle())
        .accessibilityElement(children: .combine)
    }

    private func timeAndStatus(of message: LastMessage) -> some View {
        HStack(spacing: PlazaSpacing.xxs) {
            if let status = message.myStatus {
                MessageStatusIcon(status: status)
                    .foregroundStyle(status == .failed ? Color.plazaAmountNegative : Color.plazaTextSecondary)
            }
            Text(verbatim: message.day.shortText(hour: message.hour, minute: message.minute))
                .plazaTextStyle(.caption)
                .foregroundStyle(Color.plazaTextSecondary)
        }
    }

    private var unreadBadge: some View {
        Text(verbatim: chat.unreadCount > 99 ? "99+" : "\(chat.unreadCount)")
            .plazaTextStyle(.label)
            .foregroundStyle(Color.plazaOnBrand)
            .padding(.horizontal, PlazaSpacing.xs)
            .frame(minWidth: 22, minHeight: 22)
            .background(Color.plazaBrandPrimary, in: Capsule())
            .accessibilityLabel(Text("Unread: \(Int(chat.unreadCount))"))
    }

    /// "typing…", "You: See you there", in a group "Olena: Hi all".
    private var preview: String {
        if let typing = typingText(names: chat.typing, isGroup: chat.isGroup) { return typing }
        guard let message = chat.lastMessage else { return String(localized: "No messages yet") }
        let text = message.isDeleted ? ChatText.deletedMessage : message.money?.summary ?? message.text
        let author = message.myStatus != nil ? ChatText.you : message.authorName
        return author.map { "\($0): \(text)" } ?? text
    }
}

#Preview {
    let _ = PlazaFonts.register()
    let today = ChatDay(year: 2026, month: 12, day: 21, isToday: true, isYesterday: false)
    NavigationStack {
        ChatsScreen(
            state: ChatsUiState(
                isLoading: false,
                chats: [
                    ChatItem(
                        id: "1", title: "Kateryna", isGroup: false,
                        lastMessage: LastMessage(
                            text: "The parcel is here!", myStatus: nil, authorName: nil, day: today, hour: 14, minute: 5,
                            isDeleted: false, money: nil
                        ),
                        unreadCount: 2, typing: []
                    ),
                    ChatItem(
                        id: "2", title: "Marta", isGroup: false,
                        lastMessage: LastMessage(
                            text: "See you", myStatus: .read, authorName: nil, day: today, hour: 9, minute: 0,
                            isDeleted: false, money: nil
                        ),
                        unreadCount: 0, typing: []
                    ),
                ],
                isOnline: false
            ),
            send: { _ in }
        )
    }
}
