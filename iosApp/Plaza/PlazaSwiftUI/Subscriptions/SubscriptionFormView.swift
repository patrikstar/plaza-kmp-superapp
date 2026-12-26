import PlazaDesignSystem
import Shared
import SwiftUI

typealias SubscriptionFormModel = KotlinScreenModel<
    SubscriptionFormUiState, any SubscriptionFormIntent, any SubscriptionFormEffect
>

/// A new subscription, or changes to one of mine (ADR-052) — the twin of Compose `SubscriptionFormRoute`.
struct SubscriptionFormView: View {
    let route: SubscriptionsRouteForm
    @State private var model: SubscriptionFormModel?
    /// Another one each time Kotlin asks for it.
    @State private var scrollsToTop = 0

    var body: some View {
        let overlays = model?.overlays ?? .empty
        SubscriptionFormScreen(state: model?.state ?? .loading, scrollsToTop: scrollsToTop, send: { model?.send($0) })
            .plazaOverlays(
                overlays,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .modifier(FormAlerts(overlays: overlays, onDismiss: { model?.dismiss($0) }, send: { model?.send($0) }))
            .task {
                let model = model ?? SubscriptionFormModel {
                    ViewModels.shared.subscriptionForm(store: $0, route: route)
                }
                self.model = model
                await model.observe()
            }
            .task(id: model == nil) {
                guard let model else { return }
                for await effect in model.effects {
                    switch onEnum(of: effect) {
                    case .scrollToTop: scrollsToTop += 1
                    }
                }
            }
    }
}

private extension SubscriptionFormUiState {
    static let loading = SubscriptionFormUiState(
        isLoading: true, isEditing: false, mark: nil, name: "", amount: "", currencyCode: "", currencies: [],
        period: .month, firstOn: nil, category: .other, cards: nil, cardId: nil, problem: nil, nameError: nil,
        amountError: nil, isDateOutOfRange: false, hasChanges: false
    )
}

private struct FormAlerts: ViewModifier {
    let overlays: ScreenOverlays
    let onDismiss: (any ScreenDialog) -> Void
    let send: (any SubscriptionFormIntent) -> Void

    func body(content: Content) -> some View {
        content
            .alert(
                Text("Remove \((overlays.dialog as? SubscriptionFormDialogConfirmRemove)?.name ?? "")?"),
                isPresented: overlays.presents(SubscriptionFormDialogConfirmRemove.self, onDismiss: onDismiss)
            ) {
                Button("Remove", role: .destructive) { send(SubscriptionFormIntentRemoveConfirmed.shared) }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("It is only removed from Plaza. Cancel it with the service, too, if you no longer need it.")
            }
            .alert(
                Text("Leave without saving?"),
                isPresented: overlays.presents(SubscriptionFormDialogConfirmLeave.self, onDismiss: onDismiss)
            ) {
                Button("Leave", role: .destructive) { send(SubscriptionFormIntentLeaveConfirmed.shared) }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("Your changes will be lost.")
            }
            .alert(
                Text("This card can't pay"),
                isPresented: overlays.presents(SubscriptionFormDialogCardUnusable.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("Its account may be closed. Choose another card.")
            }
    }
}

struct SubscriptionFormScreen: View {
    let state: SubscriptionFormUiState
    let scrollsToTop: Int
    let send: (any SubscriptionFormIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: state.isEditing ? Text("Subscription") : Text("New subscription"), isCompact: true)
            .asksBeforeLeaving(state.hasChanges) { send(SubscriptionFormIntentBackClicked.shared) }
            .plazaBottomActions(isVisible: !state.isLoading) {
                Button { send(SubscriptionFormIntentSaveClicked.shared) } label: {
                    state.isEditing ? Text("Save") : Text("Add")
                }
                .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
            }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading the subscription")
        } else {
            SubscriptionFields(state: state, scrollsToTop: scrollsToTop, send: send)
        }
    }
}

/// Created when the content is there, so the local texts start with the subscription being changed.
private struct SubscriptionFields: View {
    let state: SubscriptionFormUiState
    let scrollsToTop: Int
    let send: (any SubscriptionFormIntent) -> Void

    @State private var name: String
    @State private var amount: String
    @FocusState private var focusedField: Field?

    private enum Field { case name, amount }

    init(state: SubscriptionFormUiState, scrollsToTop: Int, send: @escaping (any SubscriptionFormIntent) -> Void) {
        self.state = state
        self.scrollsToTop = scrollsToTop
        self.send = send
        _name = State(initialValue: state.name)
        _amount = State(initialValue: state.amount)
    }

    var body: some View {
        ScrollViewReader { scroll in
            Form {
                nameSection.id(Field.name)
                priceSection
                daySection
                if let cards = state.cards { cardSection(cards) }
                categorySection
                if state.isEditing {
                    Section {
                        Button(role: .destructive) { send(SubscriptionFormIntentRemoveClicked.shared) } label: {
                            Text("Remove subscription").frame(maxWidth: .infinity)
                        }
                    }
                    .plazaRowBackground()
                }
            }
            .plazaListStyle()
            .scrollDismissesKeyboard(.interactively)
            .onChange(of: scrollsToTop) { withAnimation { scroll.scrollTo(Field.name, anchor: .top) } }
        }
    }

    private var nameSection: some View {
        Section {
            HStack(spacing: PlazaSpacing.sm) {
                if let mark = state.mark { ServiceMark(name: state.name, mark: mark) }
                TextField(
                    String(localized: "subscription.name", defaultValue: "Name"),
                    text: $name.onSet { send(SubscriptionFormIntentNameChanged(name: $0)) }
                )
                .textInputAutocapitalization(.sentences)
                .submitLabel(.next)
                .focused($focusedField, equals: .name)
                .onSubmit { focusedField = .amount }
            }
        } footer: {
            if let error = state.nameError { FieldErrorText(error.message) }
        }
        .plazaRowBackground()
    }

    private var priceSection: some View {
        Section {
            AmountField(
                title: "Amount",
                text: $amount.onSet { send(SubscriptionFormIntentAmountChanged(amount: $0)) },
                currencyCode: state.currencyCode
            )
            .focused($focusedField, equals: .amount)
            Picker("Currency", selection: Binding(
                get: { state.currencyCode },
                set: { send(SubscriptionFormIntentCurrencySelected(currencyCode: $0)) }
            )) {
                ForEach(state.currencies, id: \.self) { Text(verbatim: $0).tag($0) }
            }
            Picker("How often", selection: Binding(
                get: { state.period },
                set: { send(SubscriptionFormIntentPeriodSelected(period: $0)) }
            )) {
                ForEach(BillingPeriodUi.allCases, id: \.self) { Text(verbatim: $0.choiceText).tag($0) }
            }
        } footer: {
            if let error = state.amountError { FieldErrorText(error.message) }
        }
        .plazaRowBackground()
    }

    @ViewBuilder
    private var daySection: some View {
        if let firstOn = state.firstOn {
            Section {
                DatePicker(
                    "First payment",
                    selection: Binding(
                        get: { Date(epochDay: firstOn.epochDay) },
                        set: { send(SubscriptionFormIntentFirstDaySelected(epochDay: $0.epochDay)) }
                    ),
                    displayedComponents: .date
                )
                // A day must not depend on where the phone is.
                .environment(\.timeZone, .gmt)
            } footer: {
                if state.isDateOutOfRange { FieldErrorText(String(localized: "Pick a date from 2000 on")) }
            }
            .plazaRowBackground()
        }
    }

    private func cardSection(_ cards: [CardItem]) -> some View {
        Section {
            Picker("Pay from a card", selection: Binding(
                get: { state.cardId },
                set: { send(SubscriptionFormIntentCardSelected(cardId: $0)) }
            )) {
                Text("Only remind me").tag(String?.none)
                ForEach(cards, id: \.id) { card in
                    Text(verbatim: [card.name, card.number].compactMap(\.self).joined(separator: " "))
                        .tag(String?.some(card.id))
                }
            }
            .pickerStyle(.inline)
            .labelsHidden()
        } header: {
            Text("Pay from a card").textCase(nil)
        } footer: {
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                if let problem = state.problem {
                    Text(verbatim: problem.text).foregroundStyle(Color.plazaStatusWarning)
                }
                if cards.isEmpty {
                    Text("You have no card in this currency.")
                } else {
                    Text("Plaza charges the card on every payment day, today too if it is one. If something is wrong, it tries again for 3 days.")
                }
            }
        }
        .plazaRowBackground()
    }

    private var categorySection: some View {
        Section {
            Picker("Category", selection: Binding(
                get: { state.category },
                set: { send(SubscriptionFormIntentCategorySelected(category: $0)) }
            )) {
                ForEach(SubscriptionCategoryUi.allCases, id: \.self) { Text(verbatim: $0.text).tag($0) }
            }
        }
        .plazaRowBackground()
    }
}

private extension SubscriptionNameError {
    var message: String {
        switch self {
        case .required: String(localized: "subscription.name.required", defaultValue: "Enter a name")
        case .tooLong: String(localized: "Make it shorter")
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        SubscriptionFormScreen(
            state: SubscriptionFormUiState(
                isLoading: false, isEditing: true, mark: ServiceMarkUi(serviceId: "netflix", color: 0xE50914),
                name: "Netflix", amount: "", currencyCode: "EUR", currencies: ["UAH", "EUR", "USD"], period: .month,
                firstOn: FormDate(epochDay: 20813, day: 26, month: 12, year: 2026), category: .entertainment,
                cards: [
                    CardItem(id: "1", number: "•••• 4193", name: nil), CardItem(id: "2", number: "•••• 7708", name: "Online"),
                ],
                cardId: "1", problem: ProblemUi(reason: .cardFrozen, isRetried: true), nameError: nil,
                amountError: .required, isDateOutOfRange: false, hasChanges: false
            ),
            scrollsToTop: 0,
            send: { _ in }
        )
    }
}
