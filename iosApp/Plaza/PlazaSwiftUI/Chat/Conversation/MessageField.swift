import PlazaDesignSystem
import Shared
import SwiftUI

/// Where I write. Return makes a new line, as in a message it should. Above it, the message I answer or change.
/// Next to it, money, when I write with one person.
struct MessageField: View {
    let state: ConversationUiState
    /// Kotlin's text at this very moment. `state.input` comes a moment later, when I may already have typed another letter.
    let latestInput: () -> String
    let send: (any ConversationIntent) -> Void

    @State private var text = ""
    @FocusState private var isFocused: Bool

    var body: some View {
        VStack(spacing: PlazaSpacing.xs) {
            if let draft = state.draft { DraftRow(draft: draft) { send(ConversationIntentDraftCancelled.shared) } }
            HStack(alignment: .bottom, spacing: PlazaSpacing.xs) {
                if state.canUseMoney { moneyButton }
                TextField("Message", text: $text.onSet(report), axis: .vertical)
                    .lineLimit(1...5)
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextPrimary)
                    .focused($isFocused)
                    .padding(.horizontal, PlazaSpacing.sm)
                    .padding(.vertical, PlazaSpacing.xs)
                    .frame(minHeight: 40)
                    .background(
                        Color.plazaSurfaceDefault,
                        in: RoundedRectangle(cornerRadius: PlazaRadius.lg, style: .continuous)
                    )
                sendButton
            }
        }
        .padding(.horizontal, PlazaSpacing.md)
        .padding(.vertical, PlazaSpacing.xs)
        .background(Color.plazaBgCanvas)
        .onAppear(perform: takeKotlinText)
        // Kotlin cuts a text that is too long.
        .onChange(of: text) { takeKotlinText() }
        .onChange(of: state.input) { takeKotlinText() }
        .onChange(of: state.draft?.messageId) { _, draftId in if draftId != nil { isFocused = true } }
    }

    private func report(_ text: String) {
        if text != latestInput() { send(ConversationIntentInputChanged(text: text)) }
    }

    private var isEdit: Bool { state.draft is DraftEdit }

    private var moneyButton: some View {
        Button("Send or ask for money", systemImage: "plus") { send(ConversationIntentMoneyClicked.shared) }
            .labelStyle(.iconOnly)
            .fontWeight(.semibold)
            .frame(width: 40, height: 40)
            .contentShape(Rectangle())
    }

    private var sendButton: some View {
        Button {
            send(ConversationIntentSendClicked.shared)
            takeKotlinText()
        } label: {
            Image(systemName: isEdit ? "checkmark" : "arrow.up")
                .fontWeight(.semibold)
                .foregroundStyle(Color.plazaOnBrand)
                .frame(width: 40, height: 40)
                .background(Color.plazaBrandPrimary, in: Circle())
        }
        .buttonStyle(.plain)
        .disabled(!state.canSend)
        .opacity(state.canSend ? 1 : 0.4)
        .accessibilityLabel(isEdit ? Text("Save") : Text("Send"))
    }

    private func takeKotlinText() {
        let input = latestInput()
        if text != input { text = input }
    }
}

private struct DraftRow: View {
    let draft: any Draft
    let onCancel: () -> Void

    var body: some View {
        HStack {
            VStack(alignment: .leading, spacing: 0) {
                title
                    .plazaTextStyle(.label)
                    .foregroundStyle(Color.plazaTextPrimary)
                Text(verbatim: (draft as? DraftReply)?.money?.summary ?? draft.text)
                    .plazaTextStyle(.caption)
                    .foregroundStyle(Color.plazaTextSecondary)
                    .lineLimit(1)
            }
            Spacer()
            Button("Cancel", systemImage: "xmark", action: onCancel)
                .labelStyle(.iconOnly)
                .frame(width: 44, height: 44)
        }
    }

    private var title: Text {
        switch onEnum(of: draft) {
        case .edit: Text("Editing")
        case .reply(let reply): reply.authorName.map { Text("Reply to \($0)") } ?? Text("Reply to yourself")
        }
    }
}
