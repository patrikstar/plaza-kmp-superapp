import PlazaDesignSystem
import Shared
import SwiftUI

typealias TicketSearchModel = KotlinScreenModel<SearchUiState, any SearchIntent, any SearchEffect>

/// Where to and when, and what I have already (ADR-056) — the twin of Compose `SearchRoute`.
struct TicketSearchView: View {
    @State private var model: TicketSearchModel?

    var body: some View {
        TicketSearchScreen(state: model?.state ?? .loading, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? TicketSearchModel { ViewModels.shared.ticketSearch(store: $0) }
                self.model = model
                await model.observe()
            }
    }
}

private extension SearchUiState {
    static let loading = SearchUiState(
        kind: .trains, isLoading: true, cities: [], from: nil, to: nil, days: [], epochDay: nil, films: [], hold: nil,
        next: nil
    )
}

struct TicketSearchScreen: View {
    let state: SearchUiState
    let send: (any SearchIntent) -> Void

    @State private var choosing: Side?

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Tickets"))
            .plazaBottomActions(isVisible: !state.isLoading) {
                Button("Find trains") { send(SearchIntentSearchClicked.shared) }
                    .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                    .disabled(!state.canSearch)
            }
            .sheet(item: $choosing) { side in
                CitySheet(
                    title: side.text,
                    cities: state.cities,
                    selected: city(of: side),
                    onSelect: { id in
                        send(side == .from ? SearchIntentFromSelected(cityId: id) : SearchIntentToSelected(cityId: id))
                        choosing = nil
                    },
                    onCancel: { choosing = nil }
                )
            }
    }

    @ViewBuilder
    private var content: some View {
        if state.isLoading {
            ProgressView("Loading the cities")
        } else {
            ScrollView {
                VStack(alignment: .leading, spacing: PlazaSpacing.sm) {
                    if let hold = state.hold { holdCard(hold) }
                    cities
                    SectionTitle(text: Text("When"))
                    days
                    if let next = state.next {
                        SectionTitle(text: Text("Coming up"))
                        Button { send(SearchIntentOrderClicked(orderId: next.id)) } label: {
                            PlazaCard { TicketOrderRow(order: next) }
                        }
                        .buttonStyle(.plain)
                    }
                    Button("My tickets") { send(SearchIntentMyTicketsClicked.shared) }
                        .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
                    Text("The trains and the other passengers are made up, like the money that pays for them.")
                        .plazaTextStyle(.caption)
                        .foregroundStyle(Color.plazaTextSecondary)
                }
                .padding(.horizontal, PlazaSpacing.md)
                .padding(.bottom, PlazaSpacing.md)
            }
        }
    }

    private func holdCard(_ hold: HoldItem) -> some View {
        Button { send(SearchIntentHoldClicked.shared) } label: {
            PlazaCard {
                PlazaListRow(
                    title: Text("Your seats are held for \(countdownText(seconds: hold.secondsLeft))")
                        // The digits would make the row tremble every second.
                        .monospacedDigit(),
                    subtitle: Text(verbatim: hold.event.text),
                    showsDisclosure: true
                )
            }
        }
        .buttonStyle(.plain)
        .accessibilityHint(Text("Pay for the tickets"))
    }

    private var cities: some View {
        HStack(spacing: PlazaSpacing.xs) {
            PlazaRowGroup(Side.allCases, id: \.self) { side in
                ValueRow(title: side.text, value: city(of: side)?.text ?? String(localized: "Choose a city")) {
                    choosing = side
                }
                .frame(minHeight: 32)
            }
            Button { send(SearchIntentSwapClicked.shared) } label: {
                Image(systemName: "arrow.up.arrow.down")
                    .foregroundStyle(Color.plazaTextPrimary)
                    .frame(width: 44, height: 44)
                    .background(Color.plazaSurfaceMuted, in: Circle())
            }
            .accessibilityLabel(Text("Swap the cities"))
        }
    }

    private var days: some View {
        ScrollView(.horizontal) {
            LazyHStack(spacing: PlazaSpacing.xs) {
                ForEach(state.days, id: \.epochDay) { day in
                    let isSelected = day.epochDay == state.epochDay?.int64Value
                    Button { send(SearchIntentDaySelected(epochDay: day.epochDay)) } label: {
                        Text(verbatim: day.text)
                    }
                    .buttonStyle(PlazaChipStyle(isSelected: isSelected))
                    .accessibilityAddTraits(isSelected ? .isSelected : [])
                }
            }
        }
        .scrollIndicators(.hidden)
        // Up to the edge of the screen, past the padding of the rest.
        .scrollClipDisabled()
        .fixedSize(horizontal: false, vertical: true)
    }

    private func city(of side: Side) -> CityUi? { side == .from ? state.from : state.to }
}

private enum Side: CaseIterable, Identifiable {
    case from, to

    var id: Side { self }

    var text: Text {
        switch self {
        case .from: Text(String(localized: "tickets.from", defaultValue: "From"))
        case .to: Text(String(localized: "tickets.to", defaultValue: "To"))
        }
    }
}

private extension DayItem {
    var text: String {
        switch daysLeft {
        case 0: String(localized: "Today")
        case 1: String(localized: "Tomorrow")
        default: date.shortText
        }
    }
}

private struct SectionTitle: View {
    let text: Text

    var body: some View {
        text
            .plazaTextStyle(.label)
            .foregroundStyle(Color.plazaTextSecondary)
            .padding(.top, PlazaSpacing.xs)
            .accessibilityAddTraits(.isHeader)
    }
}

private struct CitySheet: View {
    let title: Text
    let cities: [CityUi]
    let selected: CityUi?
    let onSelect: (String) -> Void
    let onCancel: () -> Void

    var body: some View {
        SheetScreen(title: title, onCancel: onCancel) {
            List {
                ForEach(sorted, id: \.id) { city in
                    ChoiceRow(title: Text(verbatim: city.text), isSelected: city == selected) { onSelect(city.id) }
                }
                .plazaRowBackground()
            }
        }
    }

    private var sorted: [CityUi] {
        cities.sorted { $0.text.localizedStandardCompare($1.text) == .orderedAscending }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        TicketSearchScreen(
            state: SearchUiState(
                kind: .trains, isLoading: false, cities: [PreviewTickets.kyiv, PreviewTickets.lviv], from: PreviewTickets.kyiv,
                to: PreviewTickets.lviv,
                days: (0 ..< 5).map {
                    DayItem(epochDay: 20820 + Int64($0), daysLeft: $0, date: DateUi(year: 2027, month: 1, day: 1 + $0))
                },
                epochDay: 20820,
                films: [],
                hold: HoldItem(orderId: "1", event: PreviewTickets.dayTrain, secondsLeft: 581),
                next: TicketOrderItem(id: "2", event: PreviewTickets.dayTrain, tickets: 2, isRefunded: false)
            ),
            send: { _ in }
        )
    }
}
