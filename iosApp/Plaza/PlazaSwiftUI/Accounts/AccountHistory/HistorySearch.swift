import PlazaDesignSystem
import Shared
import SwiftUI

/// What narrows a search besides its words: the days and the amount. Each opens a sheet and shows what was set there.
struct SearchChips: View {
    let period: PeriodUi?
    let amountRange: AmountRangeUi?
    let send: (any AccountHistoryIntent) -> Void

    @State private var isPickingPeriod = false

    var body: some View {
        // Under each other when a long period and a long amount don't fit in one line.
        ViewThatFits(in: .horizontal) {
            HStack(spacing: PlazaSpacing.xs) { chips }
            VStack(alignment: .leading, spacing: 0) { chips }
        }
        .sheet(isPresented: $isPickingPeriod) {
            PeriodSheet(period: period, send: send)
        }
    }

    @ViewBuilder
    private var chips: some View {
        Button { isPickingPeriod = true } label: {
            if let period { Text(verbatim: period.text) } else { Text("Period") }
        }
        .buttonStyle(PlazaChipStyle(isSelected: period != nil))
        Button { send(AccountHistoryIntentAmountClicked.shared) } label: {
            if let amountRange { Text(verbatim: amountRange.text) } else { Text("Amount") }
        }
        .buttonStyle(PlazaChipStyle(isSelected: amountRange != nil))
    }
}

/// iOS has no picker for a range of days, so there is one for each end. It starts with the last 30 days.
private struct PeriodSheet: View {
    let period: PeriodUi?
    let send: (any AccountHistoryIntent) -> Void

    @State private var from: Date
    @State private var to: Date
    @Environment(\.dismiss) private var dismiss

    init(period: PeriodUi?, send: @escaping (any AccountHistoryIntent) -> Void) {
        self.period = period
        self.send = send
        let today = Date.todayInGMT
        _from = State(initialValue: Date(epochDay: period?.from.epochDay ?? today.epochDay - 30))
        _to = State(initialValue: Date(epochDay: period?.to.epochDay ?? today.epochDay))
    }

    var body: some View {
        SheetScreen(
            title: Text("Period"),
            confirm: Text("Apply"),
            onCancel: { dismiss() },
            onConfirm: {
                send(AccountHistoryIntentPeriodSelected(fromEpochDay: from.epochDay, toEpochDay: to.epochDay))
                dismiss()
            }
        ) {
            Form {
                Section {
                    DatePicker("From", selection: $from, in: ...to, displayedComponents: .date)
                    DatePicker("To", selection: $to, in: from...max(from, .todayInGMT), displayedComponents: .date)
                }
                .plazaRowBackground()
                if period != nil {
                    ClearButton {
                        send(AccountHistoryIntentPeriodCleared.shared)
                        dismiss()
                    }
                }
            }
            // A day must not depend on where the phone is.
            .environment(\.timeZone, .gmt)
        }
        .presentationDetents([.medium, .large])
    }
}

private extension Date {
    /// The phone's own date of today, as the days of a `PeriodUi` are counted.
    static var todayInGMT: Date {
        let now = Date.now
        return Date(epochDay: now.addingTimeInterval(TimeInterval(TimeZone.current.secondsFromGMT(for: now))).epochDay)
    }
}

/// A sheet of this screen and not a `ModalRoute` (ADR-018): it edits the screen's own filter. Kotlin opens and closes it.
struct AmountSheet: ViewModifier {
    let form: AmountFormUi?
    let canClear: Bool
    let send: (any AccountHistoryIntent) -> Void

    func body(content: Content) -> some View {
        content.sheet(item: Binding(
            get: { form.map(OpenForm.init) },
            set: { if $0 == nil, form != nil { send(AccountHistoryIntentAmountDismissed.shared) } }
        )) { open in
            AmountForm(form: open.form, canClear: canClear, send: send)
                .presentationDetents([.medium, .large])
        }
    }

    /// One and the same sheet for as long as it is open, whatever is typed.
    private struct OpenForm: Identifiable {
        let form: AmountFormUi
        let id = 0
    }
}

private struct AmountForm: View {
    let form: AmountFormUi
    let canClear: Bool
    let send: (any AccountHistoryIntent) -> Void

    @State private var from: String
    @State private var to: String
    @FocusState private var isFromFocused: Bool

    init(form: AmountFormUi, canClear: Bool, send: @escaping (any AccountHistoryIntent) -> Void) {
        self.form = form
        self.canClear = canClear
        self.send = send
        _from = State(initialValue: form.from)
        _to = State(initialValue: form.to)
    }

    var body: some View {
        SheetScreen(
            title: Text("Amount"),
            confirm: Text("Apply"),
            canConfirm: form.canApply,
            onCancel: { send(AccountHistoryIntentAmountDismissed.shared) },
            onConfirm: { send(AccountHistoryIntentAmountApplied.shared) }
        ) {
            Form {
                Section {
                    AmountField(
                        title: "From",
                        text: $from.onSet { send(AccountHistoryIntentAmountFromChanged(text: $0)) },
                        currencyCode: form.currencyCode
                    )
                        .focused($isFromFocused)
                } footer: {
                    if let error = form.fromError { FieldErrorText(error.message) }
                }
                .plazaRowBackground()
                Section {
                    AmountField(
                        title: "To",
                        text: $to.onSet { send(AccountHistoryIntentAmountToChanged(text: $0)) },
                        currencyCode: form.currencyCode
                    )
                } footer: {
                    if let error = form.toError {
                        FieldErrorText(error.message)
                    } else if form.isReversed {
                        FieldErrorText(String(localized: "“From” is more than “To”"))
                    }
                }
                .plazaRowBackground()
                if canClear {
                    ClearButton { send(AccountHistoryIntentAmountCleared.shared) }
                }
            }
        }
        .onAppear { isFromFocused = true }
    }
}

private struct ClearButton: View {
    let action: () -> Void

    var body: some View {
        Section {
            Button(action: action) { Text("Clear").frame(maxWidth: .infinity) }
        }
        .plazaRowBackground()
    }
}
