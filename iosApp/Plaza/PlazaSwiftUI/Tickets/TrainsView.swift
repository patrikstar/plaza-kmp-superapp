import PlazaDesignSystem
import Shared
import SwiftUI

typealias TrainsModel = KotlinScreenModel<TrainsUiState, any TrainsIntent, any TrainsEffect>

/// The trains of a day between two cities — the twin of Compose `TrainsRoute`.
struct TrainsView: View {
    let route: TicketsRouteTrains
    @State private var model: TrainsModel?

    var body: some View {
        TrainsScreen(state: model?.state, refresh: model?.pullToRefresh, send: { model?.send($0) })
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? TrainsModel { ViewModels.shared.trains(store: $0, route: route) }
                self.model = model
                await model.observe()
            }
    }
}

struct TrainsScreen: View {
    /// `nil` for a moment, until there is a ViewModel.
    let state: TrainsUiState?
    var refresh: PullToRefresh?
    let send: (any TrainsIntent) -> Void

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: title, isCompact: true)
    }

    private var title: Text {
        if let from = state?.from, let to = state?.to { Text(verbatim: routeText(from: from, to: to)) } else { Text("Trains") }
    }

    @ViewBuilder
    private var content: some View {
        if let state, !state.isLoading {
            if state.isEmpty {
                ContentUnavailableView(
                    "No trains",
                    systemImage: "tram",
                    description: Text("There are no direct trains left on this day. Try another day or other cities.")
                )
                .plazaPullable()
                .plazaRefreshable(refresh)
            } else {
                List {
                    ForEach(Array(state.trains.enumerated()), id: \.element.eventId) { index, train in
                        Section {
                            TrainCard(train: train) { send(TrainsIntentTrainClicked(eventId: train.eventId)) }
                        } header: {
                            if index == 0 { Text(verbatim: state.date.shortText).textCase(nil) }
                        }
                        .plazaRowBackground()
                    }
                }
                .plazaListStyle()
                .listSectionSpacing(.compact)
                .plazaRefreshable(refresh)
            }
        } else {
            ProgressView("Looking for trains")
        }
    }
}

private struct TrainCard: View {
    let train: TrainItem
    let onTap: () -> Void

    var body: some View {
        Button(action: onTap) {
            VStack(alignment: .leading, spacing: PlazaSpacing.sm) {
                EventSummary(event: train.event)
                Divider()
                if train.isSoldOut {
                    Text("Sold out")
                        .plazaTextStyle(.caption)
                        .foregroundStyle(Color.plazaTextSecondary)
                } else {
                    ForEach(train.classes, id: \.seatClass) { ClassRow(item: $0) }
                }
            }
            .padding(.vertical, PlazaSpacing.xxs)
            .contentShape(Rectangle())
        }
        .allowsHitTesting(!train.isSoldOut)
        .accessibilityElement(children: .combine)
        .accessibilityHint(train.isSoldOut ? Text(verbatim: "") : Text("Choose seats in this train"))
    }
}

private struct ClassRow: View {
    let item: ClassItem

    var body: some View {
        HStack {
            VStack(alignment: .leading, spacing: 0) {
                Text(verbatim: item.seatClass.text)
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextPrimary)
                Text(verbatim: item.free == 0 ? String(localized: "Sold out") : seatsLeftText(item.free))
                    .plazaTextStyle(.caption)
                    .foregroundStyle(Color.plazaTextSecondary)
            }
            Spacer(minLength: PlazaSpacing.xs)
            AmountText(item.price, direction: .neutral, accessibilityLabel: item.price)
        }
    }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        TrainsScreen(
            state: TrainsUiState(
                date: DateUi(year: 2027, month: 1, day: 3), isLoading: false, from: PreviewTickets.kyiv,
                to: PreviewTickets.lviv,
                trains: [
                    TrainItem(eventId: "1", event: PreviewTickets.dayTrain, classes: [
                        ClassItem(seatClass: .second, price: "₴ 649,00", free: 121),
                        ClassItem(seatClass: .first, price: "₴ 1 038,00", free: 0),
                    ]),
                    TrainItem(eventId: "2", event: PreviewTickets.dayTrain, classes: [
                        ClassItem(seatClass: .second, price: "₴ 649,00", free: 0),
                    ]),
                ]
            ),
            send: { _ in }
        )
    }
}
