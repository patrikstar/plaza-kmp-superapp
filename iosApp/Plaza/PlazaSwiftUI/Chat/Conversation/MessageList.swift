import PlazaDesignSystem
import Shared
import SwiftUI

/// The messages, the newest at the bottom. Kotlin has them newest first; here they are turned around instead of the whole list,
/// as Compose does it: a flipped `ScrollView` would mix up VoiceOver and the insets of the bars.
struct MessageList: View {
    let isGroup: Bool
    let messages: PagedItemsState<any ConversationItem>
    let onShown: (Int) -> Void
    let onRetry: () -> Void
    let send: (any ConversationIntent) -> Void

    /// Whether the newest message is on screen.
    @State private var isAtNewest = true
    /// Down to the message field.
    @State private var visibleHeight: CGFloat = 0

    var body: some View {
        let rows = rows
        ScrollViewReader { proxy in
            ScrollView {
                LazyVStack(spacing: PlazaSpacing.xs) {
                    olderMessages
                    ForEach(rows) { row in
                        view(for: row)
                            .onAppear {
                                onShown(row.index)
                                if row.index == 0 { isAtNewest = true }
                            }
                            .onDisappear { if row.index == 0 { isAtNewest = false } }
                    }
                }
                .padding(.horizontal, PlazaSpacing.md)
            }
            // A margin, not a padding: `scrollTo` stops above it, so the newest message doesn't touch the field.
            .contentMargins(.vertical, PlazaSpacing.xs, for: .scrollContent)
            // Opens at the end, and stays there when older messages are added above.
            .defaultScrollAnchor(.bottom)
            .scrollDismissesKeyboard(.interactively)
            // The keyboard and the reply above the field would cover the newest messages.
            .onGeometryChange(for: CGFloat.self) { $0.size.height - $0.safeAreaInsets.bottom } action: { visibleHeight = $0 }
            .onChange(of: visibleHeight) { old, new in
                guard new < old, isAtNewest, let newest = rows.last?.id else { return }
                withAnimation(.easeInOut(duration: PlazaMotion.fast)) { proxy.scrollTo(newest, anchor: .bottom) }
            }
            .onChange(of: rows.last?.id) { _, newest in
                // Always to my own message; to someone else's only when I'm not reading older ones.
                guard let newest, isAtNewest || rows.last?.isMine == true else { return }
                withAnimation(.easeInOut(duration: PlazaMotion.fast)) { proxy.scrollTo(newest, anchor: .bottom) }
            }
        }
    }

    private struct Row: Identifiable {
        /// In Kotlin's list, newest first.
        let index: Int
        let item: any ConversationItem
        /// Above the first of several messages by one person in a group.
        let authorName: String?

        var id: String { item.key }
        var isMine: Bool { (item as? ConversationItemMessage)?.isMine == true }
    }

    private var rows: [Row] {
        let items = messages.items
        return items.indices.reversed().map { index in
            let author = (items[index] as? ConversationItemMessage)?.authorName
            let older = index + 1 < items.count ? items[index + 1] as? ConversationItemMessage : nil
            return Row(
                index: index, item: items[index], authorName: isGroup && older?.authorName != author ? author : nil
            )
        }
    }

    @ViewBuilder
    private var olderMessages: some View {
        switch messages.status {
        case .loadingMore: ProgressView().padding(PlazaSpacing.md)
        case .moreFailed: MessagesErrorView(onRetry: onRetry)
        default: EmptyView()
        }
    }

    @ViewBuilder
    private func view(for row: Row) -> some View {
        switch onEnum(of: row.item) {
        case .dayHeader(let header):
            Text(verbatim: header.day.text)
                .plazaTextStyle(.caption)
                .foregroundStyle(Color.plazaTextSecondary)
                .padding(.vertical, PlazaSpacing.xs)
                .accessibilityAddTraits(.isHeader)
        case .message(let message):
            MessageBubble(message: message, authorName: row.authorName, send: send)
        }
    }
}
