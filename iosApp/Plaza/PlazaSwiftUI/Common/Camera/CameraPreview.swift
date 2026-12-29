import SwiftUI

/// What the camera sees; needs `CameraAccess.granted`.
struct CameraPreview: UIViewRepresentable {
    let session: CameraSession

    func makeUIView(context _: Context) -> LayerView {
        LayerView(hosted: session.previewLayer)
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
