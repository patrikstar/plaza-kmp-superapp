import PlazaDesignSystem
import Shared
import SwiftUI

/// One message: mine at the end in the brand color, theirs at the start. A failed one is sent again with a tap; a long press
/// opens the menu.
struct MessageBubble: View {
    let message: ConversationItemMessage
    /// Said above the message when the screen has to say who wrote it.
    let authorName: String?
    let send: (any ConversationIntent) -> Void

    @State private var menuCount = 0

    var body: some View {
        VStack(alignment: message.isMine ? .trailing : .leading, spacing: PlazaSpacing.xxs) {
            if let authorName {
                Text(verbatim: authorName)
                    .plazaTextStyle(.caption)
                    .foregroundStyle(Color.plazaTextSecondary)
            }
            bubble
                .onTapGesture { if isFailed { retry() } }
                .onLongPressGesture { if message.hasMenu { openMenu() } }
            if !message.reactions.isEmpty { reactions }
            if isFailed {
                Text("Not sent. Tap to try again")
                    .plazaTextStyle(.caption)
                    .foregroundStyle(Color.plazaAmountNegative)
            }
        }
        // Room on the other side, so whose message it is shows at a glance.
        .padding(message.isMine ? .leading : .trailing, PlazaSpacing.xl)
        .frame(maxWidth: .infinity, alignment: message.isMine ? .trailing : .leading)
        .sensoryFeedback(.impact, trigger: menuCount)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: spokenText))
        .accessibilityActions {
            if isFailed { Button("Send again", action: retry) }
            if let money = message.money as? MoneyUiKnown {
                if money.canAnswer { payButton(money) }
                closeButton(money)
            }
            if message.hasMenu { Button("What can be done with it", action: openMenu) }
        }
    }

    private var isFailed: Bool { message.myStatus == .failed }
    private var textColor: Color { message.isMine ? .plazaOnBrand : .plazaTextPrimary }
    private var detailColor: Color { message.isMine ? .plazaOnBrand : .plazaTextSecondary }

    private var bubble: some View {
        let shape = RoundedRectangle(cornerRadius: PlazaRadius.lg, style: .continuous)
        return VStack(alignment: .trailing, spacing: PlazaSpacing.xxs) {
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                if let quote = message.quote, !message.isDeleted { QuoteBlock(quote: quote, color: detailColor) }
                if let money = message.money {
                    moneyCard(money)
                } else {
                    Text(verbatim: message.isDeleted ? ChatText.deletedMessage : message.text)
                        .italic(message.isDeleted)
                        .plazaTextStyle(.body)
                        .foregroundStyle(textColor)
                }
            }
            HStack(spacing: PlazaSpacing.xxs) {
                if message.isEdited, !message.isDeleted { Text("edited") }
                Text(verbatim: clockTime(hour: message.hour, minute: message.minute))
                if let status = message.myStatus { MessageStatusIcon(status: status) }
            }
            .plazaTextStyle(.caption)
            .foregroundStyle(detailColor)
        }
        .padding(.horizontal, PlazaSpacing.sm)
        .padding(.vertical, PlazaSpacing.xs)
        .background(message.isMine ? Color.plazaBrandPrimary : Color.plazaSurfaceDefault, in: shape)
        .overlay { if !message.isMine { shape.strokeBorder(Color.plazaBorderSubtle) } }
        .contentShape(shape)
    }

    /// What it is, how much, how far it got, and what can be done with a request.
    @ViewBuilder
    private func moneyCard(_ money: any MoneyUi) -> some View {
        switch onEnum(of: money) {
        case .unknown:
            Text(verbatim: money.summary)
                .plazaTextStyle(.body)
                .foregroundStyle(detailColor)
        case .known(let known):
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                Text(verbatim: known.kindText)
                    .plazaTextStyle(.caption)
                    .foregroundStyle(detailColor)
                Text(verbatim: known.amount)
                    .plazaTextStyle(.title)
                    .foregroundStyle(textColor)
                if let status = money.statusText {
                    Text(verbatim: status)
                        .plazaTextStyle(.caption)
                        .foregroundStyle(detailColor)
                }
                if known.canAnswer || known.canCancel {
                    // One under the other when large text leaves no room.
                    ViewThatFits(in: .horizontal) {
                        HStack(spacing: PlazaSpacing.xs) { requestButtons(known) }
                        VStack(alignment: .leading, spacing: PlazaSpacing.xs) { requestButtons(known) }
                    }
                    .padding(.top, PlazaSpacing.xxs)
                }
            }
        }
    }

    @ViewBuilder
    private func requestButtons(_ money: MoneyUiKnown) -> some View {
        if money.canAnswer { payButton(money).buttonStyle(PlazaButtonStyle(.primary)) }
        closeButton(money)
            .buttonStyle(PlazaButtonStyle(.secondary))
            // The outlined button's dark text can't be read on my bubble's brand color.
            .background(
                message.isMine ? Color.plazaSurfaceMuted : .clear,
                in: RoundedRectangle(cornerRadius: PlazaRadius.md, style: .continuous)
            )
    }

    private func payButton(_ money: MoneyUiKnown) -> some View {
        Button("Pay") { send(ConversationIntentPayClicked(transferId: money.transferId)) }
    }

    /// Ends a request without money.
    @ViewBuilder
    private func closeButton(_ money: MoneyUiKnown) -> some View {
        if money.canAnswer {
            Button("Decline") { send(ConversationIntentDeclineClicked(transferId: money.transferId)) }
        }
        if money.canCancel {
            Button("Take back") { send(ConversationIntentCancelRequestClicked(transferId: money.transferId)) }
        }
    }

    private var reactions: some View {
        HStack(spacing: PlazaSpacing.xxs) {
            ForEach(message.reactions, id: \.emoji) { reaction in
                Button { send(ConversationIntentReactionClicked(message: message, emoji: reaction.emoji)) } label: {
                    Text(verbatim: reaction.count > 1 ? "\(reaction.emoji) \(reaction.count)" : reaction.emoji)
                        .plazaTextStyle(.caption)
                        .foregroundStyle(Color.plazaTextPrimary)
                        .padding(.horizontal, PlazaSpacing.xs)
                        .padding(.vertical, PlazaSpacing.xxs)
                        .background(Color.plazaSurfaceDefault, in: Capsule())
                        .overlay {
                            Capsule().strokeBorder(reaction.isMine ? Color.plazaBrandPrimary : Color.plazaBorderSubtle)
                        }
                }
                .buttonStyle(.plain)
            }
        }
    }

    private func retry() { send(ConversationIntentRetryClicked(messageId: message.id)) }

    private func openMenu() {
        menuCount += 1
        send(ConversationIntentMessageMenuOpened(message: message))
    }

    /// Sides and colors say nothing to VoiceOver: who, what, when and how far it got, in one phrase.
    private var spokenText: String {
        var parts = [message.isMine ? ChatText.you : message.authorName]
        if let quote = message.quote, !message.isDeleted {
            parts.append(String(localized: "in answer to \(quote.authorName ?? ChatText.you): \(quote.shownText)"))
        }
        parts.append(message.isDeleted ? ChatText.deletedMessage : message.money?.summary ?? message.text)
        parts.append(message.money?.statusText)
        if message.isEdited, !message.isDeleted { parts.append(String(localized: "edited")) }
        parts.append(clockTime(hour: message.hour, minute: message.minute))
        parts.append(message.myStatus?.text)
        if !message.reactions.isEmpty {
            let reactions = message.reactions.map { "\($0.emoji) \($0.count)" }.joined(separator: " ")
            parts.append(String(localized: "reactions: \(reactions)"))
        }
        return parts.compactMap(\.self).joined(separator: ", ")
    }
}

private extension QuoteUi {
    var shownText: String { isDeleted ? ChatText.deletedMessage : money?.summary ?? text }
}

private struct QuoteBlock: View {
    let quote: QuoteUi
    let color: Color

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            Text(verbatim: quote.authorName ?? ChatText.you).fontWeight(.semibold)
            Text(verbatim: quote.shownText)
                .italic(quote.isDeleted)
                .lineLimit(2)
        }
        .plazaTextStyle(.caption)
        .foregroundStyle(color)
        .padding(.leading, PlazaSpacing.xs)
        .overlay(alignment: .leading) { Rectangle().fill(color).frame(width: 2) }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    VStack {
        MessageBubble(
            message: ConversationItemMessage(
                id: "1", text: "Hi all!", myStatus: nil, authorName: "Olena", hour: 14, minute: 4, isEdited: false,
                isDeleted: false, quote: nil, reactions: [ReactionUi(emoji: "👍", count: 2, isMine: true)],
                canReply: true, canReact: true, canChange: false, money: nil
            ),
            authorName: "Olena", send: { _ in }
        )
        MessageBubble(
            message: ConversationItemMessage(
                id: "2", text: "Hey", myStatus: .read, authorName: nil, hour: 14, minute: 5, isEdited: true,
                isDeleted: false, quote: QuoteUi(authorName: "Olena", text: "Hi all!", isDeleted: false, money: nil),
                reactions: [], canReply: true, canReact: true, canChange: true, money: nil
            ),
            authorName: nil, send: { _ in }
        )
    }
    .padding()
}
