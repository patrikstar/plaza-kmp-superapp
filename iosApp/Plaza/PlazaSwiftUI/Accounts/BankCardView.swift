import PlazaDesignSystem
import Shared
import SwiftUI

/// A payment card drawn in SwiftUI (ADR-029) — twin of Compose `BankCardView`. `isFlipped` turns it over in 3D to its
/// back (the CVV). A frozen card is drawn muted, with a label, never by color alone.
///
/// With an `accountName` the front says which account the card spends from instead of the holder: the main screen. Frozen,
/// that front says so in place of the expiry date.
struct BankCardView: View {
    let face: CardFace
    var accountName: String?
    var isFlipped = false

    @Environment(\.accessibilityReduceMotion) private var reduceMotion

    var body: some View {
        FlipView(angle: isFlipped ? 180 : 0) {
            CardFront(face: face, accountName: accountName).modifier(CardSurface(face: face))
        } back: {
            CardBack(cvv: face.cvv).modifier(CardSurface(face: face))
        }
        .overlay {
            // With an account name the front places the badge itself: the number stays readable.
            if face.isFrozen, accountName == nil { FrozenBadge() }
        }
        .animation(reduceMotion ? nil : .easeInOut(duration: 0.4), value: isFlipped)
        // A card has a fixed size: larger text would push the number out of it. VoiceOver reads all of it.
        .dynamicTypeSize(...DynamicTypeSize.xLarge)
        .accessibilityElement(children: .ignore)
        .accessibilityLabel(Text(verbatim: accessibilityText))
    }

    private var accessibilityText: String {
        guard let accountName else { return face.accessibilityText }
        return "\(face.accessibilityText), \(String(localized: "Pays from \(accountName)"))"
    }
}

extension View {
    /// ISO/IEC 7810 ID-1, the size of every payment card, on everything the slider of the main screen shows.
    func bankCardSize() -> some View {
        frame(maxWidth: .infinity, maxHeight: .infinity)
            .aspectRatio(85.6 / 53.98, contentMode: .fit)
    }
}

/// Changes sides halfway through the turn, when the card stands on its edge.
private struct FlipView<Front: View, Back: View>: View, Animatable {
    var angle: Double
    @ViewBuilder let front: Front
    @ViewBuilder let back: Back

    var animatableData: Double {
        get { angle }
        set { angle = newValue }
    }

    var body: some View {
        ZStack {
            front.opacity(angle < 90 ? 1 : 0)
            // Turned once more, so it doesn't read mirrored.
            back
                .rotation3DEffect(.degrees(180), axis: (x: 0, y: 1, z: 0))
                .opacity(angle < 90 ? 0 : 1)
        }
        .rotation3DEffect(.degrees(angle), axis: (x: 0, y: 1, z: 0), perspective: 0.4)
    }
}

private struct CardSurface: ViewModifier {
    let face: CardFace

    func body(content: Content) -> some View {
        content
            .foregroundStyle(face.isFrozen ? Color.plazaTextPrimary : Color.plazaOnBrand)
            .bankCardSize()
            .background(color)
            .clipShape(RoundedRectangle(cornerRadius: PlazaRadius.xl, style: .continuous))
    }

    /// Each network has its own color, so two cards are told apart at a glance.
    private var color: Color {
        if face.isFrozen { return .plazaSurfaceMuted }
        return face.networkKey == "mastercard" ? .plazaBankCardMastercard : .plazaBankCardVisa
    }
}

private struct CardFront: View {
    let face: CardFace
    let accountName: String?

    var body: some View {
        VStack(alignment: .leading, spacing: 0) {
            HStack(spacing: PlazaSpacing.sm) {
                // The contact chip: a plain rounded square, enough to read as a card.
                RoundedRectangle(cornerRadius: PlazaRadius.sm, style: .continuous)
                    .opacity(0.6)
                    .frame(width: 36, height: 28)
                Text(verbatim: face.name ?? "")
                    .plazaTextStyle(.rowTitle)
                    .frame(maxWidth: .infinity, alignment: .leading)
                Text(verbatim: networkName(face.networkKey))
                    .plazaTextStyle(.title)
                    .layoutPriority(1)
            }
            Spacer()
            Text(verbatim: face.number)
                .plazaTextStyle(.headline)
                .monospacedDigit()
                .minimumScaleFactor(0.5)
            Spacer()
            HStack(alignment: .bottom) {
                Group {
                    if let accountName {
                        Text("Pays from \(accountName)")
                    } else {
                        Text(verbatim: face.holder)
                    }
                }
                .plazaTextStyle(.label)
                .frame(maxWidth: .infinity, alignment: .leading)
                if face.isFrozen, accountName != nil {
                    FrozenBadge()
                } else {
                    VStack(alignment: .trailing, spacing: 0) {
                        Text("Valid thru").plazaTextStyle(.caption)
                        Text(verbatim: face.expiry).plazaTextStyle(.label)
                    }
                }
            }
        }
        .lineLimit(1)
        .padding(PlazaSpacing.md)
    }
}

private struct CardBack: View {
    let cvv: String

    var body: some View {
        VStack(spacing: PlazaSpacing.md) {
            // The magnetic stripe.
            Color.plazaTextPrimary.frame(height: 40)
            HStack(spacing: PlazaSpacing.sm) {
                RoundedRectangle(cornerRadius: PlazaRadius.sm, style: .continuous)
                    .fill(Color.plazaSurfaceMuted)
                    .frame(height: 32)
                VStack(alignment: .trailing, spacing: 0) {
                    Text(verbatim: "CVV").plazaTextStyle(.caption)
                    Text(verbatim: cvv).plazaTextStyle(.title).monospacedDigit()
                }
            }
            .padding(.horizontal, PlazaSpacing.md)
            Spacer(minLength: 0)
        }
        .padding(.top, PlazaSpacing.lg)
    }
}

private struct FrozenBadge: View {
    var body: some View {
        Text("Frozen")
            .plazaTextStyle(.label)
            .foregroundStyle(Color.plazaTextPrimary)
            .padding(.horizontal, PlazaSpacing.md)
            .padding(.vertical, PlazaSpacing.xs)
            .background(Color.plazaSurfaceRaised, in: RoundedRectangle(cornerRadius: PlazaRadius.md, style: .continuous))
    }
}

extension CardFace {
    static let preview = CardFace(
        id: "visa", networkKey: "visa", number: "•••• 4821", expiry: "08/29", cvv: "•••", holder: "OLENA KOVAL",
        isFrozen: false, name: nil
    )
}

#Preview {
    @Previewable @State var isFlipped = false
    let _ = PlazaFonts.register()
    VStack {
        BankCardView(face: .preview, isFlipped: isFlipped)
        BankCardView(face: .preview, accountName: "Regular account · UAH")
        Button("Flip") { isFlipped.toggle() }
    }
    .padding()
    .background(Color.plazaBgCanvas)
}
