import PlazaDesignSystem
import Shared
import SwiftUI

/// The plan of a carriage, as the server draws it (ADR-056) — twin of Compose `SeatPlanCanvas`. A seat's state has a shape
/// besides its color: a cross for a taken one and a check mark for mine. VoiceOver gets a label, and the list instead.
struct SeatPlanView: View {
    let plan: SectionPlanUi
    let onSeatTap: (_ seatId: String) -> Void

    /// A seat is 10 units wide, which makes it 48 points: big enough for a finger (ADR-010).
    private static let maxUnit: CGFloat = 4.8
    /// Half of the gap between two seats, so that a tap there isn't lost.
    private static let tapMargin: CGFloat = 4.8

    var body: some View {
        // A carriage is longer than a phone is wide, so it stands.
        let isTurned = plan.width > plan.height
        let width = CGFloat(isTurned ? plan.height : plan.width)
        let height = CGFloat(isTurned ? plan.width : plan.height)
        GeometryReader { proxy in
            let unit = proxy.size.width / width
            Canvas { context, size in
                let carriage = Path(roundedRect: CGRect(origin: .zero, size: size), cornerRadius: SeatDrawing.corner * 2)
                // A wall at the end would otherwise square off the corner.
                context.clip(to: carriage)
                context.fill(carriage, with: .color(.plazaSurfaceDefault))
                for shape in plan.shapes {
                    context.fill(
                        Path(shape.area.rect(unit: unit, isTurned: isTurned)),
                        with: .color(shape.kind == .wall ? .plazaTextSecondary : .plazaBorderSubtle)
                    )
                }
                for seat in plan.seats {
                    SeatDrawing(status: seat.status, seatClass: seat.seatClass, number: seat.number)
                        .draw(in: seat.area.rect(unit: unit, isTurned: isTurned), context: context)
                }
            }
            .contentShape(Rectangle())
            .onTapGesture { point in
                let seat = plan.seats.first {
                    $0.area.rect(unit: unit, isTurned: isTurned)
                        .insetBy(dx: -Self.tapMargin, dy: -Self.tapMargin)
                        .contains(point)
                }
                if let seat { onSeatTap(seat.id) }
            }
        }
        .aspectRatio(width / height, contentMode: .fit)
        .frame(maxWidth: width * Self.maxUnit)
    }
}

/// A seat of the legend, drawn as in the plan.
struct SeatSample: View {
    let status: SeatStatusUi
    let seatClass: SeatClassUi

    var body: some View {
        Canvas { context, size in
            SeatDrawing(status: status, seatClass: seatClass, number: nil)
                .draw(in: CGRect(origin: .zero, size: size), context: context)
        }
        .frame(width: 24, height: 24)
        .accessibilityHidden(true)
    }
}

private struct SeatDrawing {
    static let corner: CGFloat = 8
    private static let line: CGFloat = 1.5

    let status: SeatStatusUi
    let seatClass: SeatClassUi
    /// `nil` in the legend.
    let number: String?

    func draw(in rect: CGRect, context: GraphicsContext) {
        let stroke = StrokeStyle(lineWidth: Self.line, lineCap: .round, lineJoin: .round)
        context.fill(Path(roundedRect: rect, cornerRadius: Self.corner), with: .color(fill))
        if status == .taken {
            context.stroke(cross(in: rect.middle.square(half: rect.width * 0.18)), with: .color(content), style: stroke)
            return
        }
        if status == .free {
            // The line stays inside, so that the canvas doesn't cut it.
            let border = rect.insetBy(dx: Self.line / 2, dy: Self.line / 2)
            context.stroke(Path(roundedRect: border, cornerRadius: Self.corner), with: .color(content), style: stroke)
        }
        if seatClass == .first || seatClass == .comfort {
            let inner = rect.insetBy(dx: Self.line * 2, dy: Self.line * 2)
            context.stroke(
                Path(roundedRect: inner, cornerRadius: Self.corner - Self.line),
                with: .color(content),
                lineWidth: Self.line / 2
            )
        }
        let markCenter = number == nil ? rect.middle : CGPoint(x: rect.midX, y: rect.minY + rect.height * 0.74)
        let markArea = markCenter.square(half: rect.width * (number == nil ? 0.2 : 0.11))
        let mark = status == .chosen ? checkMark(in: markArea) : berthMark(in: markArea)
        if let mark { context.stroke(mark, with: .color(content), style: stroke) }
        if let number {
            let middle = rect.minY + rect.height * (mark == nil ? 0.5 : 0.36)
            // A fixed size: a larger one doesn't fit into a seat, and the list grows with the system's font.
            let text = Text(verbatim: number).font(.custom(PlazaTypographyTokens.label.fontName, fixedSize: 14))
            context.draw(text.foregroundStyle(content), at: CGPoint(x: rect.midX, y: middle))
        }
    }

    private var content: Color {
        switch status {
        case .free: .plazaTextPrimary
        case .taken: .plazaTextSecondary
        case .chosen: .plazaOnBrand
        }
    }

    private var fill: Color {
        switch status {
        case .free: .plazaBgCanvas
        case .taken: .plazaSurfaceMuted
        case .chosen: .plazaBrandPrimary
        }
    }

    private func cross(in area: CGRect) -> Path {
        Path { path in
            path.move(to: CGPoint(x: area.minX, y: area.minY))
            path.addLine(to: CGPoint(x: area.maxX, y: area.maxY))
            path.move(to: CGPoint(x: area.maxX, y: area.minY))
            path.addLine(to: CGPoint(x: area.minX, y: area.maxY))
        }
    }

    private func checkMark(in area: CGRect) -> Path {
        Path { path in
            path.move(to: CGPoint(x: area.minX, y: area.midY))
            path.addLine(to: CGPoint(x: area.minX + area.width * 0.4, y: area.maxY))
            path.addLine(to: CGPoint(x: area.maxX, y: area.minY))
        }
    }

    /// An arrow up or down; `nil` for a seat.
    private func berthMark(in area: CGRect) -> Path? {
        let isUp: Bool
        switch seatClass {
        case .upperBerth: isUp = true
        case .lowerBerth: isUp = false
        case .first, .second, .standard, .comfort, .other: return nil
        }
        let (tip, base) = isUp ? (area.minY, area.maxY) : (area.maxY, area.minY)
        return Path { path in
            path.move(to: CGPoint(x: area.minX, y: base))
            path.addLine(to: CGPoint(x: area.midX, y: tip))
            path.addLine(to: CGPoint(x: area.maxX, y: base))
        }
    }
}

private extension AreaUi {
    func rect(unit: CGFloat, isTurned: Bool) -> CGRect {
        let (x, y, width, height) = (CGFloat(x), CGFloat(y), CGFloat(width), CGFloat(height))
        return isTurned
            ? CGRect(x: y * unit, y: x * unit, width: height * unit, height: width * unit)
            : CGRect(x: x * unit, y: y * unit, width: width * unit, height: height * unit)
    }
}

private extension CGRect {
    var middle: CGPoint { CGPoint(x: midX, y: midY) }
}

private extension CGPoint {
    func square(half: CGFloat) -> CGRect { CGRect(x: x - half, y: y - half, width: half * 2, height: half * 2) }
}
