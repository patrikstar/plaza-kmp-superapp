import PhotosUI
import PlazaDesignSystem
import Shared
import SwiftUI

typealias ListingFormModel = KotlinScreenModel<ListingFormUiState, any ListingFormIntent, any ListingFormEffect>

/// A new listing, or changes to one of mine — the twin of Compose `ListingFormRoute`.
struct ListingFormView: View {
    let route: MarketplaceRouteForm
    @State private var model: ListingFormModel?
    @State private var fieldToShow: FieldToShow?

    var body: some View {
        let overlays = model?.overlays ?? .empty
        ListingFormScreen(state: model?.state ?? .loading, fieldToShow: fieldToShow, send: { model?.send($0) })
            .plazaOverlays(
                overlays,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .modifier(FormAlerts(overlays: overlays, onDismiss: { model?.dismiss($0) }, send: { model?.send($0) }))
            .task {
                let model = model ?? ListingFormModel { ViewModels.shared.listingForm(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
            .task(id: model == nil) {
                guard let model else { return }
                for await effect in model.effects {
                    switch onEnum(of: effect) {
                    case .fieldNeedsFixing(let effect):
                        fieldToShow = FieldToShow(field: effect.field, number: (fieldToShow?.number ?? 0) + 1)
                    }
                }
            }
    }
}

/// `number` is another one each time Kotlin asks for it, also for the same field.
struct FieldToShow: Equatable {
    let field: ListingField
    let number: Int
}

private extension ListingFormUiState {
    static let loading = ListingFormUiState(
        isLoading: true, isEditing: false, photos: [], maxPhotos: 0, title: "", descriptionText: "", price: "",
        currencyCode: "", currencies: [], category: nil, condition: .used, city: "", errors: [:], hasChanges: false
    )
}

private struct FormAlerts: ViewModifier {
    let overlays: ScreenOverlays
    let onDismiss: (any ScreenDialog) -> Void
    let send: (any ListingFormIntent) -> Void

    func body(content: Content) -> some View {
        content
            .alert(
                Text("You need an account in \((overlays.dialog as? ListingFormDialogAccountNeeded)?.currencyCode ?? "")"),
                isPresented: overlays.presents(ListingFormDialogAccountNeeded.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("The money for the sale will go there. Open one on the main screen, or choose another currency.")
            }
            .reservedAlert(isPresented: overlays.presents(ListingFormDialogReserved.self, onDismiss: onDismiss))
            .alert(
                Text("Some photos can’t be read"),
                isPresented: overlays.presents(ListingFormDialogPhotosUnreadable.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("Check the connection if they are in the cloud, or pick others.")
            }
            .alert(
                Text("Too many photos"),
                isPresented: overlays.presents(ListingFormDialogTooManyPhotos.self, onDismiss: onDismiss)
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                let max = (overlays.dialog as? ListingFormDialogTooManyPhotos)?.max ?? 0
                Text("A listing can have up to \(Int(max)). The rest weren’t added.")
            }
            .alert(
                Text("Leave without saving?"),
                isPresented: overlays.presents(ListingFormDialogConfirmLeave.self, onDismiss: onDismiss)
            ) {
                Button("Leave", role: .destructive) { send(ListingFormIntentLeaveConfirmed.shared) }
                Button("Cancel", role: .cancel) {}
            } message: {
                Text("What you changed here will be lost.")
            }
    }
}

struct ListingFormScreen: View {
    let state: ListingFormUiState
    let fieldToShow: FieldToShow?
    let send: (any ListingFormIntent) -> Void

    @State private var picked: [PhotosPickerItem] = []

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: state.isEditing ? Text("Edit the listing") : Text("New listing"), isCompact: true)
            .asksBeforeLeaving(state.hasChanges) { send(ListingFormIntentBackClicked.shared) }
            .plazaBottomActions(isVisible: !state.isLoading) {
                Button { send(ListingFormIntentSaveClicked.shared) } label: {
                    state.isEditing ? Text("Save") : Text("Publish")
                }
                .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                .disabled(!picked.isEmpty)
            }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading the listing")
        } else {
            ListingFields(state: state, fieldToShow: fieldToShow, picked: $picked, send: send)
        }
    }
}

/// Created when the content is there, so the local texts start with the listing being changed.
private struct ListingFields: View {
    let state: ListingFormUiState
    let fieldToShow: FieldToShow?
    @Binding var picked: [PhotosPickerItem]
    let send: (any ListingFormIntent) -> Void

    @State private var title: String
    @State private var description: String
    @State private var price: String
    @State private var city: String

    init(
        state: ListingFormUiState, fieldToShow: FieldToShow?, picked: Binding<[PhotosPickerItem]>,
        send: @escaping (any ListingFormIntent) -> Void
    ) {
        self.state = state
        self.fieldToShow = fieldToShow
        _picked = picked
        self.send = send
        _title = State(initialValue: state.title)
        _description = State(initialValue: state.descriptionText)
        _price = State(initialValue: state.price)
        _city = State(initialValue: state.city)
    }

    var body: some View {
        ScrollViewReader { scroll in
            Form {
                photosSection.id(ListingField.photos)
                textSections
                priceSection.id(ListingField.price)
                choiceSection.id(ListingField.category)
                Section {
                    TextField("City", text: reporting($city, as: .city))
                        .textInputAutocapitalization(.words)
                        .textContentType(.addressCity)
                } footer: {
                    error(of: .city)
                }
                .plazaRowBackground()
                .id(ListingField.city)
            }
            .plazaListStyle()
            .scrollDismissesKeyboard(.interactively)
            .onChange(of: fieldToShow) { _, new in
                if let new { withAnimation { scroll.scrollTo(new.field, anchor: .top) } }
            }
        }
    }

    private var photosSection: some View {
        Section {
            FormPhotos(state: state, picked: $picked, send: send)
                .plazaButtonRow()
        } header: {
            Text("Photos · \(state.photos.count) of \(Int(state.maxPhotos))").textCase(nil)
        } footer: {
            if state.errors[.photos] != nil {
                FieldErrorText(String(localized: "Add at least one photo"))
            } else if state.photos.count > 1 {
                Text("Tap a photo to make it the cover.")
            }
        }
    }

    @ViewBuilder
    private var textSections: some View {
        Section {
            TextField("What are you selling?", text: reporting($title, as: .title))
                .textInputAutocapitalization(.sentences)
        } footer: {
            error(of: .title)
        }
        .plazaRowBackground()
        .id(ListingField.title)
        Section {
            TextField("Description", text: reporting($description, as: .theDescription), axis: .vertical)
                .textInputAutocapitalization(.sentences)
                .lineLimit(4...10)
        } footer: {
            error(of: .theDescription)
        }
        .plazaRowBackground()
        .id(ListingField.theDescription)
    }

    private var priceSection: some View {
        Section {
            AmountField(title: "Price", text: reporting($price, as: .price), currencyCode: state.currencyCode)
            Picker("Currency", selection: Binding(
                get: { state.currencyCode },
                set: { send(ListingFormIntentCurrencySelected(currencyCode: $0)) }
            )) {
                ForEach(state.currencies, id: \.self) { Text(verbatim: $0).tag($0) }
            }
        } footer: {
            error(of: .price)
        }
        .plazaRowBackground()
    }

    private var choiceSection: some View {
        Section {
            Picker("Category", selection: Binding(
                get: { state.category },
                set: { if let category = $0 { send(ListingFormIntentCategorySelected(category: category)) } }
            )) {
                // Only until one is chosen: there is no way back to none.
                if state.category == nil { Text("Not chosen").tag(CategoryUi?.none) }
                ForEach(CategoryUi.allCases, id: \.self) { Text(verbatim: $0.text).tag(CategoryUi?.some($0)) }
            }
            Picker("Condition", selection: Binding(
                get: { state.condition },
                set: { send(ListingFormIntentConditionSelected(condition: $0)) }
            )) {
                ForEach(ConditionUi.allCases, id: \.self) { Text(verbatim: $0.text).tag($0) }
            }
        } footer: {
            if state.errors[.category] != nil { FieldErrorText(String(localized: "Choose a category")) }
        }
        .plazaRowBackground()
    }

    private func reporting(_ text: Binding<String>, as field: ListingField) -> Binding<String> {
        text.onSet { send(ListingFormIntentTextChanged(field: field, text: $0)) }
    }

    @ViewBuilder
    private func error(of field: ListingField) -> some View {
        if let error = state.errors[field] { FieldErrorText(error.message) }
    }
}

private extension ListingFieldError {
    var message: String {
        switch self {
        case .required: String(localized: "Fill this in")
        case .tooLong: String(localized: "Too long")
        case .amountFormat: AmountInputError.invalidFormat.message
        case .amountTooPrecise: AmountInputError.tooManyFractionDigits.message
        case .amountNotPositive: AmountInputError.notPositive.message
        case .amountTooLarge: AmountInputError.tooLarge.message
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        ListingFormScreen(
            state: ListingFormUiState(
                isLoading: false, isEditing: false,
                photos: [FormPhotoPublished(id: "1", previewUrl: ""), FormPhotoPublished(id: "2", previewUrl: "")],
                maxPhotos: 8, title: "City bike with a basket", descriptionText: "", price: "", currencyCode: "UAH",
                currencies: ["UAH", "EUR", "USD"], category: nil, condition: .used, city: "",
                errors: [.price: .required, .category: .required], hasChanges: false
            ),
            fieldToShow: nil,
            send: { _ in }
        )
    }
}
