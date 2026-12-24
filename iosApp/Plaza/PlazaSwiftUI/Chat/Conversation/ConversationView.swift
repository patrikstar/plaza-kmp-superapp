import PlazaDesignSystem
import Shared
import SwiftUI

typealias ConversationModel = KotlinScreenModel<ConversationUiState, any ConversationIntent, any ConversationEffect>

/// One conversation (ADR-031) — the twin of Compose `ConversationRoute`. The messages are paged and have their own flow
/// next to the state, like the history of an account.
struct ConversationView: View {
    let conversationId: String
    @State private var model: ConversationModel?
    @State private var items: PagedItems<any ConversationItem>?
    @State private var messages = PagedItemsState<any ConversationItem>(items: [], status: .loading)
    @State private var isOnScreen = false
    @Environment(\.scenePhase) private var scenePhase

    var body: some View {
        let overlays = model?.overlays ?? .empty
        ConversationScreen(
            state: model?.state ?? .loading,
            messages: messages,
            latestInput: { model?.latestState.input ?? "" },
            onShown: { items?.onShown(index: Int32($0)) },
            onRetry: { items?.retry() },
            send: { model?.send($0) }
        )
        .plazaOverlays(
            overlays,
            onDismiss: { model?.dismiss($0) },
            onAction: { model?.onDialogAction($0, $1) }
        )
        .alert(
            Text("Delete the message?"),
            isPresented: overlays.presents(ConversationDialogConfirmDelete.self, onDismiss: { model?.dismiss($0) }),
            presenting: overlays.dialog as? ConversationDialogConfirmDelete
        ) { dialog in
            Button("Delete", role: .destructive) {
                model?.send(ConversationIntentDeleteConfirmed(messageId: dialog.messageId))
            }
            Button("Cancel", role: .cancel) {}
        } message: { _ in
            Text("It will be deleted for everyone in the chat.")
        }
        .task {
            let model = model ?? makeModel()
            self.model = model
            await model.observe()
        }
        // `items` is there once the task above has made the ViewModel. Both run only while the screen is visible.
        .task(id: items == nil) { await observeMessages() }
        .onAppear { isOnScreen = true }
        .onDisappear { isOnScreen = false }
        // Only messages somebody could see are read. Told again when the ViewModel is there.
        .onChange(of: Visibility(isVisible: isOnScreen && scenePhase == .active, hasModel: model != nil), initial: true) {
            _, visibility in
            model?.send(ConversationIntentVisibilityChanged(isVisible: visibility.isVisible))
        }
    }

    private struct Visibility: Equatable {
        let isVisible: Bool
        let hasModel: Bool
    }

    private func observeMessages() async {
        guard let items else { return }
        // Throws only when the task is cancelled.
        async let pages: Void? = try? await skie(items).keepLoading()
        for await newMessages in items.state {
            messages = newMessages
        }
        _ = await pages
    }

    private func makeModel() -> ConversationModel {
        ConversationModel { store in
            let viewModel = ViewModels.shared.conversation(store: store, conversationId: conversationId)
            items = ViewModels.shared.conversationItems(viewModel: viewModel)
            return viewModel
        }
    }
}

private extension ConversationUiState {
    static let loading = ConversationUiState(
        isLoading: true, title: "", isGroup: false, participants: [], typing: [], isOnline: true, input: "", draft: nil,
        menu: nil, moneyForm: nil, canUseMoney: false
    )
}

struct ConversationScreen: View {
    let state: ConversationUiState
    let messages: PagedItemsState<any ConversationItem>
    let latestInput: () -> String
    let onShown: (Int) -> Void
    let onRetry: () -> Void
    let send: (any ConversationIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text(verbatim: state.title), isCompact: true)
            .toolbar {
                if let subtitle {
                    ToolbarItem(placement: .principal) {
                        VStack(spacing: 0) {
                            Text(verbatim: state.title)
                                .plazaTextStyle(.rowTitle)
                                .foregroundStyle(Color.plazaTextPrimary)
                            Text(verbatim: subtitle)
                                .plazaTextStyle(.caption)
                                .foregroundStyle(Color.plazaTextSecondary)
                        }
                        .lineLimit(1)
                        .accessibilityElement(children: .combine)
                        .accessibilityAddTraits(.isHeader)
                    }
                }
            }
            .safeAreaInset(edge: .bottom, spacing: 0) {
                if !state.isLoading { MessageField(state: state, latestInput: latestInput, send: send) }
            }
            .modifier(MessageMenuSheet(menu: state.menu, send: send))
            .modifier(MoneySheet(form: state.moneyForm, send: send))
    }

    /// What matters most right now: no connection, someone writing, or who is in the group.
    private var subtitle: String? {
        if !state.isOnline { return String(localized: "Waiting for the connection…") }
        if let typing = typingText(names: state.typing, isGroup: state.isGroup) { return typing }
        return state.isGroup && !state.participants.isEmpty ? state.participants.joined(separator: ", ") : nil
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading || messages.status == .loading {
            ProgressView("Loading the chat")
        } else {
            switch messages.status {
            case .failed:
                MessagesErrorView(onRetry: onRetry)
            case .empty:
                ContentUnavailableView(
                    "No messages yet",
                    systemImage: "bubble.left.and.bubble.right",
                    description: Text("Write the first one.")
                )
            default:
                MessageList(
                    isGroup: state.isGroup, messages: messages, onShown: onShown, onRetry: onRetry, send: send
                )
            }
        }
    }
}

struct MessagesErrorView: View {
    let onRetry: () -> Void

    var body: some View {
        VStack(spacing: PlazaSpacing.xs) {
            Text("The messages didn’t load.")
                .plazaTextStyle(.body)
                .foregroundStyle(Color.plazaTextPrimary)
            Button("Try again", action: onRetry)
        }
        .padding(PlazaSpacing.md)
        .frame(maxWidth: .infinity)
    }
}
