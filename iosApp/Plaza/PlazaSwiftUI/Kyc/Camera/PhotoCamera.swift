import AVFoundation
import UIKit

/// The camera with photos as its output. Pictures are upright JPEGs without metadata, small enough for the server, and only
/// in memory: they don't get into the gallery (ADR-039).
final class PhotoCamera {
    /// Shows the whole picture, as it will be sent.
    let session: CameraSession

    private let output = AVCapturePhotoOutput()
    /// The system doesn't keep the delegate of a photo that is being taken.
    private var delegate: PhotoDelegate?

    init(lens: CameraSession.Lens) {
        session = CameraSession(lens: lens, output: output, preset: .photo, gravity: .resizeAspect)
    }

    /// `nil` when it failed.
    func takePicture() async -> Data? {
        #if targetEnvironment(simulator)
            return Self.simulatedPicture.jpegData(compressionQuality: 0.85)
        #else
            // Without a running camera the call below throws an Objective-C exception, which Swift can't catch.
            guard let connection = output.connection(with: .video), connection.isActive else { return nil }
            session.turnUpright(connection)
            let file = await withCheckedContinuation { continuation in
                let delegate = PhotoDelegate { continuation.resume(returning: $0) }
                self.delegate = delegate
                output.capturePhoto(with: AVCapturePhotoSettings(), delegate: delegate)
            }
            delegate = nil
            guard let file else { return nil }
            // As on Android, small print stays readable, and a photo takes a few hundred kilobytes.
            return await Task.detached { smallJPEG(from: file, maxSide: 1600, maxBytes: 2_000_000) }.value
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

private nonisolated final class PhotoDelegate: NSObject, AVCapturePhotoCaptureDelegate {
    private let onFile: (Data?) -> Void

    init(onFile: @escaping (Data?) -> Void) {
        self.onFile = onFile
    }

    func photoOutput(_: AVCapturePhotoOutput, didFinishProcessingPhoto photo: AVCapturePhoto, error: (any Error)?) {
        onFile(error == nil ? photo.fileDataRepresentation() : nil)
    }
}
