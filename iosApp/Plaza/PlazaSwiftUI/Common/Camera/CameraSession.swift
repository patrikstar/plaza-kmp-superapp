import AVFoundation

/// AVFoundation's session with one camera and one output of the caller's; `CameraPreview` shows it — the twin of Kotlin
/// `CameraSession` for iOS-Compose.
final class CameraSession {
    enum Lens { case back, front }

    let previewLayer: AVCaptureVideoPreviewLayer

    private let session = AVCaptureSession()
    /// Starting and stopping the session blocks the thread for a moment.
    private let queue = DispatchQueue(label: "plaza.camera")
    private let rotation: AVCaptureDevice.RotationCoordinator?
    private var previewAngle: NSKeyValueObservation?
    private var isOnScreen = false

    /// - Parameter gravity: whether the whole picture is seen, or it fills the view.
    init(lens: Lens, output: AVCaptureOutput, preset: AVCaptureSession.Preset, gravity: AVLayerVideoGravity) {
        previewLayer = AVCaptureVideoPreviewLayer(session: session)
        previewLayer.videoGravity = gravity
        // An iPad may be asked for a camera it doesn't have.
        let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: lens == .back ? .back : .front)
            ?? AVCaptureDevice.default(for: .video)
        rotation = device.map { [previewLayer] in
            AVCaptureDevice.RotationCoordinator(device: $0, previewLayer: previewLayer)
        }
        session.beginConfiguration()
        session.sessionPreset = preset
        if let device, let input = try? AVCaptureDeviceInput(device: device), session.canAddInput(input) {
            session.addInput(input)
        }
        if session.canAddOutput(output) { session.addOutput(output) }
        session.commitConfiguration()
        // Told on the main queue.
        previewAngle = rotation?.observe(\.videoRotationAngleForHorizonLevelPreview, options: [.initial, .new]) {
            [previewLayer] rotation, _ in
            MainActor.assumeIsolated {
                previewLayer.connection?.turn(to: rotation.videoRotationAngleForHorizonLevelPreview)
            }
        }
    }

    func start() {
        isOnScreen = true
        if previewLayer.session == nil { previewLayer.session = session }
        queue.async { [session] in session.startRunning() }
    }

    /// A layer that still has its session waits for the session when it is freed, and runs the main run loop meanwhile.
    /// SwiftUI frees it in the middle of an update, where that is a crash. So the camera lives until the layer is empty.
    func stop() {
        isOnScreen = false
        queue.async { [session] in
            session.stopRunning()
            DispatchQueue.main.async { self.detachPreview() }
        }
    }

    /// What is captured through `connection` will be upright.
    func turnUpright(_ connection: AVCaptureConnection) {
        if let rotation { connection.turn(to: rotation.videoRotationAngleForHorizonLevelCapture) }
    }

    private func detachPreview() {
        // The screen may have come back in the meantime.
        if !isOnScreen { previewLayer.session = nil }
    }
}

private extension AVCaptureConnection {
    func turn(to angle: CGFloat) {
        if isVideoRotationAngleSupported(angle) { videoRotationAngle = angle }
    }
}
