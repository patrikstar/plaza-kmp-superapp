import PlazaDesignSystem
import Shared
import SwiftUI

/// A sheet of this screen and not a `ModalRoute` (ADR-018): it edits the screen's own filters. Kotlin opens and closes it.
struct FiltersSheet: ViewModifier {
    let form: FiltersFormUi?
    let canClear: Bool
    let send: (any FeedIntent) -> Void

    func body(content: Content) -> some View {
        content.sheet(item: Binding(
            get: { form.map(OpenForm.init) },
            set: { if $0 == nil, form != nil { send(FeedIntentFiltersDismissed.shared) } }
        )) { open in
            FiltersForm(form: open.form, canClear: canClear, send: send)
                .presentationDetents([.medium, .large])
        }
    }

    /// One and the same sheet for as long as it is open, whatever is chosen.
    private struct OpenForm: Identifiable {
        let form: FiltersFormUi
        let id = 0
    }
}

private struct FiltersForm: View {
    let form: FiltersFormUi
    let canClear: Bool
    let send: (any FeedIntent) -> Void

    @State private var minPrice: String
    @State private var maxPrice: String

    init(form: FiltersFormUi, canClear: Bool, send: @escaping (any FeedIntent) -> Void) {
        self.form = form
        self.canClear = canClear
        self.send = send
        _minPrice = State(initialValue: form.minPrice)
        _maxPrice = State(initialValue: form.maxPrice)
    }

    var body: some View {
        SheetScreen(
            title: Text("Filters"),
            confirm: Text("Apply"),
            canConfirm: form.canApply,
            onCancel: { send(FeedIntentFiltersDismissed.shared) },
            onConfirm: { send(FeedIntentFiltersApplied.shared) }
        ) {
            Form {
                Section {
                    Picker("Condition", selection: Binding(
                        get: { form.condition },
                        set: { send(FeedIntentConditionSelected(condition: $0)) }
                    )) {
                        Text("Any").tag(ConditionUi?.none)
                        ForEach(ConditionUi.allCases, id: \.self) { Text(verbatim: $0.text).tag(ConditionUi?.some($0)) }
                    }
                    Picker("Currency", selection: Binding(
                        get: { form.currencyCode },
                        set: { send(FeedIntentCurrencySelected(currencyCode: $0)) }
                    )) {
                        Text("Any").tag(String?.none)
                        ForEach(form.currencies, id: \.self) { Text(verbatim: $0).tag(String?.some($0)) }
                    }
                } footer: {
                    if form.currencyCode == nil {
                        Text("Choose a currency to filter by price and to see the cheapest first.")
                    }
                }
                .plazaRowBackground()
                if let currencyCode = form.currencyCode { priceSections(currencyCode) }
                if canClear {
                    Section {
                        Button { send(FeedIntentFiltersCleared.shared) } label: {
                            Text("Clear filters").frame(maxWidth: .infinity)
                        }
                    }
                    .plazaRowBackground()
                }
            }
        }
    }

    @ViewBuilder
    private func priceSections(_ currencyCode: String) -> some View {
        Section {
            AmountField(
                title: "Price from",
                text: $minPrice.onSet { send(FeedIntentMinPriceChanged(text: $0)) },
                currencyCode: currencyCode
            )
        } footer: {
            if let error = form.minPriceError { FieldErrorText(error.message) }
        }
        .plazaRowBackground()
        Section {
            AmountField(
                title: "Price to",
                text: $maxPrice.onSet { send(FeedIntentMaxPriceChanged(text: $0)) },
                currencyCode: currencyCode
            )
        } footer: {
            if let error = form.maxPriceError {
                FieldErrorText(error.message)
            } else if form.isReversed {
                FieldErrorText(String(localized: "Must not be lower than “from”"))
            }
        }
        .plazaRowBackground()
        Section {
            Picker("Order", selection: Binding(
                get: { form.isCheapestFirst },
                set: { send(FeedIntentCheapestFirstChanged(isOn: $0)) }
            )) {
                Text("Newest first").tag(false)
                Text("Cheapest first").tag(true)
            }
        }
        .plazaRowBackground()
    }
}
