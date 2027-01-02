import PlazaDesignSystem
import Shared
import SwiftUI

typealias SeatsModel = KotlinScreenModel<SeatsUiState, any SeatsIntent, any SeatsEffect>

/// The seats of a train, which other people take at the same time (ADR-056) — the twin of Compose `SeatsRoute`.
struct SeatsView: View {
    let route: TicketsRouteSeats
    @State private var model: SeatsModel?
    @State private var toast: String?

    var body: some View {
        let overlays = model?.overlays ?? .empty
        SeatsScreen(state: model?.state ?? .loading, toast: $toast, send: { model?.send($0) })
            .plazaOverlays(
                overlays,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .alert(
                Text("It’s too late"),
                isPresented: overlays.presents(SeatsDialogEventStarted.self, onDismiss: { model?.dismiss($0) })
            ) {
                Button("OK", role: .cancel) {}
            } message: {
                Text("This train has already left.")
            }
            .task {
                let model = model ?? SeatsModel { ViewModels.shared.seats(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
            .task(id: model == nil) {
                guard let model else { return }
                for await effect in model.effects {
                    switch onEnum(of: effect) {
                    case .seatsGone(let gone): toast = String(localized: "Somebody has just taken: \(gone.seats.text)")
                    case .tooManySeats(let limit): toast = String(localized: "You can buy up to \(Int(limit.max)) seats at once")
                    }
                }
            }
    }
}

private extension SeatsUiState {
    static let loading = SeatsUiState(
        isLoading: true, event: nil, sections: [], section: nil, isList: false, chosen: [], total: nil
    )
}

private extension [ChosenSeat] {
    var text: String { map { seatText(section: $0.section, row: $0.row, number: $0.number) }.joined(separator: "; ") }
}

struct SeatsScreen: View {
    let state: SeatsUiState
    @Binding var toast: String?
    let send: (any SeatsIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            // Above the button, which would be under it.
            .plazaToast($toast)
            .plazaScreen(title: Text("Choose seats"), isCompact: true)
            .plazaBottomActions(isVisible: state.section != nil) {
                // Here, and not over the plan: the plan would move under the finger with the first seat.
                VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
                    if !state.chosen.isEmpty {
                        Text("Yours: \(state.chosen.text)")
                            .plazaTextStyle(.body)
                            .foregroundStyle(Color.plazaTextPrimary)
                    }
                    Button { send(SeatsIntentContinueClicked.shared) } label: {
                        if let total = state.total {
                            Text("Continue · \(total)")
                        } else {
                            Text(String(localized: "seats.choose", defaultValue: "Choose seats"))
                        }
                    }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                    .disabled(state.chosen.isEmpty)
                }
            }
    }

    @ViewBuilder
    private var content: some View {
        if let section = state.section {
            let freeSeats = section.seats.filter { $0.status != .taken }
            ScrollView {
                LazyVStack(alignment: .leading, spacing: PlazaSpacing.sm) {
                    if let event = state.event {
                        Text(verbatim: "\(event.text) · \(event.startsAt.timeAndDayText)")
                            .plazaTextStyle(.caption)
                            .foregroundStyle(Color.plazaTextSecondary)
                    }
                    sections(selected: section)
                    Picker("View", selection: isList) {
                        Text("Plan").tag(false)
                        Text("List").tag(true)
                    }
                    .pickerStyle(.segmented)
                    if !state.isList {
                        Legend(classes: section.classes)
                        SeatPlanView(plan: section) { send(SeatsIntentSeatClicked(seatId: $0)) }
                            .frame(maxWidth: .infinity)
                            .accessibilityElement()
                            .accessibilityAddTraits(.isImage)
                            .accessibilityLabel(Text("Plan of car \(section.name)"))
                            .accessibilityValue(Text(verbatim: seatsLeftText(Int32(freeSeats.count))))
                            .accessibilityHint(Text("Open the list to choose seats with VoiceOver."))
                    } else if freeSeats.isEmpty {
                        Text("There are no free seats in this car.")
                            .plazaTextStyle(.body)
                            .foregroundStyle(Color.plazaTextSecondary)
                    } else {
                        ForEach(freeSeats, id: \.id) { seat in
                            SeatRow(seat: seat) { send(SeatsIntentSeatClicked(seatId: seat.id)) }
                        }
                    }
                }
                .padding(.horizontal, PlazaSpacing.md)
                .padding(.bottom, PlazaSpacing.md)
            }
        } else {
            ProgressView("Loading the seats")
        }
    }

    private var isList: Binding<Bool> {
        Binding(get: { state.isList }, set: { send(SeatsIntentListToggled(isList: $0)) })
    }

    private func sections(selected: SectionPlanUi) -> some View {
        ScrollView(.horizontal) {
            HStack(spacing: PlazaSpacing.xs) {
                ForEach(state.sections, id: \.id) { item in
                    let isSelected = item.id == selected.id
                    Button { send(SeatsIntentSectionSelected(sectionId: item.id)) } label: {
                        Text("Car \(item.name) · \(Int(item.free))")
                    }
                    .buttonStyle(PlazaChipStyle(isSelected: isSelected))
                    .accessibilityLabel(Text("Car \(item.name)"))
                    .accessibilityValue(Text(verbatim: seatsLeftText(item.free)))
                    .accessibilityAddTraits(isSelected ? .isSelected : [])
                }
            }
        }
        .scrollIndicators(.hidden)
        .scrollClipDisabled()
    }
}

private struct Legend: View {
    let classes: [ClassPriceUi]

    var body: some View {
        VStack(alignment: .leading, spacing: PlazaSpacing.xs) {
            ForEach(classes, id: \.seatClass) { item in
                row(.free, item.seatClass, Text(verbatim: "\(item.seatClass.text) · \(item.price)"))
            }
            HStack(spacing: PlazaSpacing.md) {
                row(.taken, .other, Text("Taken"))
                row(.chosen, .other, Text("Yours"))
            }
        }
    }

    private func row(_ status: SeatStatusUi, _ seatClass: SeatClassUi, _ text: Text) -> some View {
        HStack(spacing: PlazaSpacing.xs) {
            SeatSample(status: status, seatClass: seatClass)
            text
                .plazaTextStyle(.caption)
                .foregroundStyle(Color.plazaTextSecondary)
        }
    }
}

private struct SeatRow: View {
    let seat: SeatUi
    let onTap: () -> Void

    var body: some View {
        let isChosen = seat.status == .chosen
        Button(action: onTap) {
            HStack(spacing: PlazaSpacing.sm) {
                Image(systemName: isChosen ? "checkmark.circle.fill" : "circle")
                    .font(.title3)
                    .foregroundStyle(isChosen ? Color.plazaBrandPrimary : Color.plazaTextSecondary)
                    .accessibilityHidden(true)
                VStack(alignment: .leading, spacing: 0) {
                    Text("Seat \(seat.number)")
                        .plazaTextStyle(.rowTitle)
                        .foregroundStyle(Color.plazaTextPrimary)
                    Text(verbatim: seat.seatClass.text)
                        .plazaTextStyle(.caption)
                        .foregroundStyle(Color.plazaTextSecondary)
                }
                Spacer(minLength: PlazaSpacing.xs)
                AmountText(seat.price, direction: .neutral, accessibilityLabel: seat.price)
            }
            .padding(.horizontal, PlazaSpacing.md)
            .padding(.vertical, PlazaSpacing.sm)
            .background(Color.plazaSurfaceDefault, in: RoundedRectangle(cornerRadius: PlazaRadius.lg, style: .continuous))
        }
        .buttonStyle(.plain)
        .accessibilityElement(children: .combine)
        .accessibilityAddTraits(isChosen ? .isSelected : [])
    }
}

/// A short carriage with places like the server's.
private func previewSection(_ seatClasses: [SeatClassUi]) -> SectionPlanUi {
    let across = Int32(seatClasses.count)
    return SectionPlanUi(
        id: "2", name: "2", width: 128, height: across * 12 + 16,
        seats: (0 ..< 10 * across).map { index in
            let place = index % across
            let status: SeatStatusUi = index == 5 || index == 6 ? .chosen : index % 3 == 0 ? .taken : .free
            return SeatUi(
                id: "2-\(index + 1)", number: "\(index + 1)", seatClass: seatClasses[Int(place)], price: "₴ 649,00",
                status: status,
                area: AreaUi(x: 4 + index / across * 12, y: 4 + place * 12 + (place >= 2 ? 10 : 0), width: 10, height: 10),
                row: nil
            )
        },
        shapes: [ShapeUi(kind: .wall, area: AreaUi(x: 0, y: 0, width: 2, height: across * 12 + 16))],
        classes: seatClasses.map { ClassPriceUi(seatClass: $0, price: "₴ 649,00") }
    )
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        SeatsScreen(
            state: SeatsUiState(
                isLoading: false, event: PreviewTickets.dayTrain,
                sections: (1 ... 5).map { SectionItem(id: "\($0)", name: "\($0)", free: $0 * 7) },
                section: previewSection([.upperBerth, .lowerBerth, .first]), isList: false,
                chosen: ["6", "7"].map { ChosenSeat(id: "2-\($0)", section: "2", number: $0, row: nil) },
                total: "₴ 1 298,00"
            ),
            toast: .constant(nil),
            send: { _ in }
        )
    }
}
