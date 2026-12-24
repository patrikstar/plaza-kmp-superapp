import PlazaDesignSystem
import Shared
import SwiftUI

/// Takes one photo: aim, look at it, use it or take it again — the twin of Compose `PhotoCameraScreen`.
struct PhotoCameraView: View {
    let kind: KycPhotoKind
    let onConfirm: (Data) -> Void

    @State private var access = CameraAccess.current
    @Environment(\.openURL) private var openURL

    var body: some View {
        switch access {
        case .granted:
            CameraContent(kind: kind, onConfirm: onConfirm)
        case .asking:
            // The system's dialog is over this screen.
            Color.clear.task { access = await CameraAccess.ask() }
        case .denied:
            ContentUnavailableView {
                Label("Plaza can’t use the camera", systemImage: "camera")
            } description: {
                Text("Allow it to photograph your document and take a selfie.")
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
                description: Text("Continue on a phone with a camera: your application is saved.")
            )
        }
    }
}

private struct CameraContent: View {
    let kind: KycPhotoKind
    let onConfirm: (Data) -> Void

    @State private var camera: PhotoCamera?
    @State private var picture: Data?
    @State private var isTaking = false
    @State private var hasFailed = false
    @Environment(\.verticalSizeClass) private var verticalSizeClass

    var body: some View {
        // A phone on its side: the picture and the buttons next to each other.
        let isWide = verticalSizeClass == .compact
        let layout = isWide
            ? AnyLayout(HStackLayout(spacing: PlazaSpacing.md))
            : AnyLayout(VStackLayout(spacing: PlazaSpacing.sm))
        layout {
            viewport
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(.black)
                .clipShape(RoundedRectangle(cornerRadius: PlazaRadius.lg))
            VStack(spacing: PlazaSpacing.xs) {
                hint
                    .plazaTextStyle(.body)
                    .foregroundStyle(Color.plazaTextSecondary)
                    .multilineTextAlignment(.center)
                buttons
            }
            .frame(maxWidth: isWide ? 260 : .infinity)
        }
        .padding(.horizontal, PlazaSpacing.md)
        .padding(.vertical, PlazaSpacing.xs)
        .onAppear {
            let camera = camera ?? PhotoCamera(lens: kind == .selfie ? .front : .back)
            self.camera = camera
            camera.start()
        }
        .onDisappear { camera?.stop() }
    }

    @ViewBuilder
    private var viewport: some View {
        if let picture, let image = UIImage(data: picture) {
            Image(uiImage: image)
                .resizable()
                .scaledToFit()
                .accessibilityLabel(Text("The photo you took"))
        } else if let camera {
            CameraPreview(camera: camera)
                .overlay { AimingFrame(kind: kind) }
                .accessibilityHidden(true)
        }
    }

    private var hint: Text {
        if hasFailed { return Text("That didn’t work. Try again.") }
        if picture != nil {
            return kind == .selfie ? Text("Is your face clear and sharp?") : Text("Is everything sharp and readable?")
        }
        return switch kind {
        case .documentFront: Text("Fit the front of your document into the frame.")
        case .documentBack: Text("Now the back of your document.")
        case .selfie: Text("Look into the camera and keep your face in the oval.")
        }
    }

    @ViewBuilder
    private var buttons: some View {
        if let picture {
            Button("Use this photo") { onConfirm(picture) }
                .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
            Button("Take it again") { self.picture = nil }
                .buttonStyle(PlazaButtonStyle(.secondary, fullWidth: true))
        } else {
            Button("Take the photo", action: takePicture)
                .buttonStyle(PlazaButtonStyle(.primary, fullWidth: true))
                .disabled(isTaking)
        }
    }

    private func takePicture() {
        guard let camera else { return }
        isTaking = true
        Task {
            picture = await camera.takePicture()
            hasFailed = picture == nil
            isTaking = false
        }
    }
}

private struct CameraPreview: UIViewRepresentable {
    let camera: PhotoCamera

    func makeUIView(context _: Context) -> LayerView {
        LayerView(hosted: camera.previewLayer)
    }

    func updateUIView(_: LayerView, context _: Context) {}

    /// A layer isn't laid out by itself.
    final class LayerView: UIView {
        private let hosted: CALayer

        init(hosted: CALayer) {
            self.hosted = hosted
            super.init(frame: .zero)
            layer.addSublayer(hosted)
        }

        @available(*, unavailable)
        required init?(coder _: NSCoder) {
            fatalError("Not used from storyboards")
        }

        override func layoutSubviews() {
            super.layoutSubviews()
            CATransaction.begin()
            CATransaction.setDisableActions(true)
            hosted.frame = bounds
            CATransaction.commit()
        }
    }
}

/// Where the document or the face belongs. Only helps to aim: the whole picture is sent.
private struct AimingFrame: View {
    let kind: KycPhotoKind

    var body: some View {
        GeometryReader { geometry in
            let frame = frame(in: geometry.size)
            // The opening is cut out of the shade: both are one path, filled where they don't overlap.
            Path { path in
                path.addRect(CGRect(origin: .zero, size: geometry.size))
                path.addPath(outline(in: frame))
            }
            .fill(.black.opacity(0.5), style: FillStyle(eoFill: true))
            outline(in: frame).stroke(.white, lineWidth: 2)
        }
    }

    private func outline(in frame: CGRect) -> Path {
        kind == .selfie ? Path(ellipseIn: frame) : Path(roundedRect: frame, cornerRadius: PlazaRadius.md)
    }

    private func frame(in size: CGSize) -> CGRect {
        // Width to height: of a face, and of an ID card (ISO/IEC 7810 ID-1); a passport's page is a little taller.
        let (share, ratio) = kind == .selfie ? (0.65, 0.77) : (0.9, 1.586)
        // Whichever side of the view is the tighter one.
        let width = min(size.width, size.height * ratio) * share
        let height = width / ratio
        return CGRect(x: (size.width - width) / 2, y: (size.height - height) / 2, width: width, height: height)
    }
}
