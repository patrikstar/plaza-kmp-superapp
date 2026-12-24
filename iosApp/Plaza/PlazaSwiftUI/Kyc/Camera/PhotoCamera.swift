import AVFoundation
import UIKit

/// AVFoundation's session with one camera and photos as its output. Pictures are upright JPEGs without metadata, small
/// enough for the server, and only in memory: they don't get into the gallery (ADR-039).
final class PhotoCamera {
    enum Lens { case back, front }

    /// The whole picture, as it will be sent.
    let previewLayer: AVCaptureVideoPreviewLayer

    private let session = AVCaptureSession()
    private let output = AVCapturePhotoOutput()
    /// Starting and stopping the session blocks the thread for a moment.
    private let queue = DispatchQueue(label: "plaza.kyc.camera")
    private let rotation: AVCaptureDevice.RotationCoordinator?
    private var previewAngle: NSKeyValueObservation?
    private var isOnScreen = false
    /// The system doesn't keep the delegate of a photo that is being taken.
    private var delegate: PhotoDelegate?

    init(lens: Lens) {
        previewLayer = AVCaptureVideoPreviewLayer(session: session)
        previewLayer.videoGravity = .resizeAspect
        // An iPad may be asked for a camera it doesn't have.
        let device = AVCaptureDevice.default(.builtInWideAngleCamera, for: .video, position: lens == .back ? .back : .front)
            ?? AVCaptureDevice.default(for: .video)
        rotation = device.map { [previewLayer] in
            AVCaptureDevice.RotationCoordinator(device: $0, previewLayer: previewLayer)
        }
        session.beginConfiguration()
        session.sessionPreset = .photo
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

    private func detachPreview() {
        // The screen may have come back in the meantime.
        if !isOnScreen { previewLayer.session = nil }
    }

    /// `nil` when it failed.
    func takePicture() async -> Data? {
        #if targetEnvironment(simulator)
            return Self.simulatedPicture.jpegData(compressionQuality: 0.85)
        #else
            // Without a running camera the call below throws an Objective-C exception, which Swift can't catch.
            guard let connection = output.connection(with: .video), connection.isActive else { return nil }
            if let rotation { connection.turn(to: rotation.videoRotationAngleForHorizonLevelCapture) }
            let file = await withCheckedContinuation { continuation in
                let delegate = PhotoDelegate { continuation.resume(returning: $0) }
                self.delegate = delegate
                output.capturePhoto(with: AVCapturePhotoSettings(), delegate: delegate)
            }
            delegate = nil
            guard let file else { return nil }
            return await Task.detached { smallJPEG(from: file) }.value
        #endif
    }

    #if targetEnvironment(simulator)
        /// The simulator has no camera, and without a picture nobody could finish the check there.
        private static var simulatedPicture: UIImage {
            let size = CGSize(width: 1200, height: 1600)
            let format = UIGraphicsImageRendererFormat()
            format.scale = 1
            return UIGraphicsImageRenderer(size: size, format: format).image { context in
                UIColor.systemIndigo.setFill()
                context.fill(CGRect(origin: .zero, size: size))
                ("Simulator" as NSString).draw(
                    at: CGPoint(x: 320, y: 740),
                    withAttributes: [.font: UIFont.boldSystemFont(ofSize: 110), .foregroundColor: UIColor.white]
                )
            }
        }
    #endif
}

private extension AVCaptureConnection {
    func turn(to angle: CGFloat) {
        if isVideoRotationAngleSupported(angle) { videoRotationAngle = angle }
    }
}

private nonisolated final class PhotoDelegate: NSObject, AVCapturePhotoCaptureDelegate {
    private let onFile: (Data?) -> Void

    init(onFile: @escaping (Data?) -> Void) {
        self.onFile = onFile
    }

    func photoOutput(_: AVCapturePhotoOutput, didFinishProcessingPhoto photo: AVCapturePhoto, error: (any Error)?) {
        onFile(error == nil ? photo.fileDataRepresentation() : nil)
    }
}

/// Drawn anew: upright, and without the metadata of the camera's file, such as the place. As on Android, small print stays
/// readable, and a photo takes a few hundred kilobytes (the server's limit is 2 MB).
private nonisolated func smallJPEG(from file: Data) -> Data? {
    guard let picture = UIImage(data: file) else { return nil }
    let maxSide = 1600.0
    let scale = min(1, maxSide / max(picture.size.width, picture.size.height))
    let size = CGSize(width: picture.size.width * scale, height: picture.size.height * scale)
    let format = UIGraphicsImageRendererFormat()
    // Pixels, not the points of this screen.
    format.scale = 1
    format.opaque = true
    return UIGraphicsImageRenderer(size: size, format: format).jpegData(withCompressionQuality: 0.85) { _ in
        picture.draw(in: CGRect(origin: .zero, size: size))
    }
}
