import PlazaDesignSystem
import Shared
import SwiftUI

/// Where from and where to, with the times of the clocks there; one sentence for VoiceOver — twin of Compose `EventSummary`.
struct EventSummary: View {
    let event: EventUi

    var body: some View {
        if let train = event.train {
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                HStack {
                    Text("Train \(train.number)")
                    Spacer()
                    Text(verbatim: durationText(minutes: train.minutesOnTheWay))
                }
                .plazaTextStyle(.caption)
                .foregroundStyle(Color.plazaTextSecondary)
                HStack(alignment: .top, spacing: PlazaSpacing.md) {
                    Stop(time: event.startsAt, city: train.from, alignment: .leading)
                    Stop(time: train.arrivesAt, city: train.to, alignment: .trailing)
                }
            }
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(Text(verbatim: description(of: train)))
        } else {
            VStack(alignment: .leading, spacing: PlazaSpacing.xxs) {
                HStack {
                    Text(verbatim: event.startsAt.timeAndDayText)
                    Spacer()
                    if let film = event.film { Text("Hall \(film.hall)") }
                }
                .plazaTextStyle(.caption)
                .foregroundStyle(Color.plazaTextSecondary)
                Text(verbatim: event.text)
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextPrimary)
            }
            .accessibilityElement(children: .combine)
        }
    }

    private func description(of train: TrainUi) -> String {
        let (leaves, arrives) = (event.startsAt.timeAndDayText, train.arrivesAt.timeAndDayText)
        let duration = durationText(minutes: train.minutesOnTheWay)
        return String(
            localized: "From \(train.from.text) to \(train.to.text), leaves at \(leaves), arrives at \(arrives), \(duration) on the way"
        )
    }
}

private struct Stop: View {
    let time: WallTimeUi
    let city: CityUi
    let alignment: HorizontalAlignment

    var body: some View {
        VStack(alignment: alignment, spacing: 0) {
            Text(verbatim: time.timeText)
                .plazaTextStyle(.title)
                .foregroundStyle(Color.plazaTextPrimary)
            Text(verbatim: city.text)
                .plazaTextStyle(.body)
                .foregroundStyle(Color.plazaTextPrimary)
                .multilineTextAlignment(alignment == .leading ? .leading : .trailing)
            Text(verbatim: time.date.shortText)
                .plazaTextStyle(.caption)
                .foregroundStyle(Color.plazaTextSecondary)
        }
        .frame(maxWidth: .infinity, alignment: Alignment(horizontal: alignment, vertical: .top))
    }
}

/// An order in a list — twin of Compose `OrderRow`.
struct TicketOrderRow: View {
    let order: TicketOrderItem

    var body: some View {
        PlazaListRow(
            title: Text(verbatim: order.event.text),
            subtitle: Text(verbatim: details.joined(separator: " · ")),
            showsDisclosure: true
        )
        .accessibilityElement(children: .combine)
        .accessibilityHint(Text("Open the tickets"))
    }

    private var details: [String] {
        [
            order.event.startsAt.timeAndDayText,
            String(localized: "\(Int(order.tickets)) tickets"),
            order.isRefunded ? String(localized: "Returned") : nil,
        ].compactMap(\.self)
    }
}

/// Made-up data for previews — twin of Compose `PreviewTickets`.
enum PreviewTickets {
    static let kyiv = CityUi(id: "KYI", name: "Kyiv", localNames: ["uk": "Київ"])
    static let lviv = CityUi(id: "LVI", name: "Lviv", localNames: ["uk": "Львів"])

    static let dayTrain = EventUi(
        title: "Train 101 Kyiv – Lviv",
        startsAt: WallTimeUi(date: DateUi(year: 2027, month: 1, day: 3), hour: 6, minute: 45),
        train: TrainUi(
            number: "101", from: kyiv, to: lviv,
            arrivesAt: WallTimeUi(date: DateUi(year: 2027, month: 1, day: 3), hour: 12, minute: 40),
            minutesOnTheWay: 355
        ),
        film: nil
    )

    static let tickets = ["13", "14"].map {
        TicketUi(
            seatId: "2-\($0)", section: "2", number: $0, seatClass: .second, price: "₴ 649,00",
            qrText: "plaza://tickets/0123456789abcdef\($0)",
            row: nil
        )
    }
}
