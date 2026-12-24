import SwiftUI

/// A small round button that narrows a list and stays filled while it does — twin of Compose `PlazaFilterChip`.
public struct PlazaChipStyle: ButtonStyle {
    private let isSelected: Bool

    public init(isSelected: Bool) {
        self.isSelected = isSelected
    }

    public func makeBody(configuration: Configuration) -> some View {
        configuration.label
            .plazaTextStyle(.label)
            .foregroundStyle(isSelected ? Color.plazaOnBrand : Color.plazaTextPrimary)
            .padding(.horizontal, PlazaSpacing.sm)
            .frame(minHeight: 36)
            .background(isSelected ? Color.plazaBrandPrimary : Color.plazaSurfaceDefault, in: Capsule())
            // 44 pt to tap, 36 to look at.
            .padding(.vertical, 4)
            .contentShape(Rectangle())
            .opacity(configuration.isPressed ? 0.7 : 1)
            .accessibilityAddTraits(isSelected ? .isSelected : [])
    }
}
