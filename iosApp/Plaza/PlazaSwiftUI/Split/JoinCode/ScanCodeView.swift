import PlazaDesignSystem
import Shared
import SwiftUI

typealias ScanCodeModel = KotlinScreenModel<ScanCodeUiState, any ScanCodeIntent, any ScanCodeEffect>

/// The camera looks for the QR code of a group — the twin of Compose `ScanCodeRoute`.
struct ScanCodeView: View {
    @State private var model: ScanCodeModel?
    @State private var access = CameraAccess.current
    @Environment(\.openURL) private var openURL

    var body: some View {
        content
            .frame(maxWidth: .infinity, maxHeight: .infinity)
            .plazaScreen(title: Text("Scan QR code"), isCompact: true)
            .plazaOverlays(
                model?.overlays ?? .empty,
                onDismiss: { model?.dismiss($0) },
                onAction: { model?.onDialogAction($0, $1) }
            )
            .task {
                let model = model ?? ScanCodeModel { ViewModels.shared.scanCode(store: $0) }
                self.model = model
                await model.observe()
            }
    }

    @ViewBuilder
    private var content: some View {
        switch access {
        case .granted:
            ScanCodeScreen(isForeignCode: model?.state.isForeignCode ?? false) {
                QrScanner { model?.send(ScanCodeIntentCodeScanned(text: $0)) }
            }
        case .asking:
            // The system's dialog is over this screen.
            Color.clear.task { access = await CameraAccess.ask() }
        case .denied:
            ContentUnavailableView {
                Label("Plaza can’t use the camera", systemImage: "camera")
            } description: {
                Text("Allow it to scan the QR code of a group.")
            } actions: {
                Button("Allow the camera") {
                    if let settings = URL(string: UIApplication.openSettingsURLString) { openURL(settings) }
                }
                .buttonStyle(PlazaButtonStyle(.primary))
            }
        case .unavailable:
            ContentUnavailableView(
                "There is no camera here",
                systemImage: "camera",
                description: Text("Ask somebody in the group to invite you by email.")
            )
        }
    }
}

/// Stateless rendering; `camera` is whatever shows the picture.
struct ScanCodeScreen<Camera: View>: View {
    let isForeignCode: Bool
    @ViewBuilder let camera: Camera

    var body: some View {
        VStack(alignment: .leading, spacing: PlazaSpacing.sm) {
            Text(verbatim: isForeignCode ? foreign : String(localized: "Point the camera at the QR code of a group."))
                .plazaTextStyle(.body)
                .foregroundStyle(Color.plazaTextSecondary)
            camera
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(.black)
                .clipShape(RoundedRectangle(cornerRadius: PlazaRadius.lg, style: .continuous))
        }
        .padding(.horizontal, PlazaSpacing.md)
        .padding(.vertical, PlazaSpacing.xs)
        .onChange(of: isForeignCode) { _, isForeignCode in
            if isForeignCode { AccessibilityNotification.Announcement(foreign).post() }
        }
    }

    private var foreign: String { String(localized: "This QR code isn’t from a Plaza group.") }
}

#Preview {
    let _ = PlazaFonts.register()
    NavigationStack {
        ScanCodeScreen(isForeignCode: true) { Color.black }
            .plazaScreen(title: Text("Scan QR code"), isCompact: true)
    }
}
