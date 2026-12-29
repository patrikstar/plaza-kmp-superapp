import AVFoundation
import SwiftUI

/// What the back camera sees, filling the view; needs `CameraAccess.granted`. Nothing it sees leaves the phone.
struct QrScanner: View {
    /// The text of every QR code in the picture, again and again while it is there.
    let onCode: @MainActor (String) -> Void

    @State private var reader: QrReader?

    var body: some View {
        #if targetEnvironment(simulator)
            // The simulator has no camera: the code's text comes from the clipboard (`xcrun simctl pbcopy booted`).
            PasteButton(payloadType: String.self) { $0.forEach(onCode) }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
        #else
            ZStack {
                if let reader { CameraPreview(session: reader.session) }
            }
            .accessibilityHidden(true)
            .onAppear {
                let reader = reader ?? QrReader(onCode: onCode)
                self.reader = reader
                reader.session.start()
            }
            .onDisappear { reader?.session.stop() }
        #endif
    }
}

/// The camera with QR codes as its output.
private final class QrReader {
    let session: CameraSession

    private let output = AVCaptureMetadataOutput()
    /// The output doesn't keep it.
    private let delegate: QrDelegate

    init(onCode: @escaping @MainActor (String) -> Void) {
        delegate = QrDelegate(onCode: onCode)
        session = CameraSession(lens: .back, output: output, preset: .high, gravity: .resizeAspectFill)
        output.setMetadataObjectsDelegate(delegate, queue: .main)
        // Known only once the output belongs to a session with a camera. A type that isn't there throws an Objective-C
        // exception, which Swift can't catch.
        if output.availableMetadataObjectTypes.contains(.qr) { output.metadataObjectTypes = [.qr] }
    }
}

private nonisolated final class QrDelegate: NSObject, AVCaptureMetadataOutputObjectsDelegate {
    private let onCode: @MainActor (String) -> Void

    init(onCode: @escaping @MainActor (String) -> Void) {
        self.onCode = onCode
    }

    func metadataOutput(
        _: AVCaptureMetadataOutput,
        didOutput metadataObjects: [AVMetadataObject],
        from _: AVCaptureConnection
    ) {
        let texts = metadataObjects.compactMap { ($0 as? AVMetadataMachineReadableCodeObject)?.stringValue }
        // Told on the main queue.
        MainActor.assumeIsolated { texts.forEach(onCode) }
    }
}
