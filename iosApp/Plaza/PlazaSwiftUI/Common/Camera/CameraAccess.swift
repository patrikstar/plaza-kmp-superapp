import AVFoundation

/// May the app use the camera? iOS asks once, and after a refusal only the system settings can change it. It restarts the
/// app when they do, so nothing has to watch for that.
enum CameraAccess {
    case granted
    /// The system is asking right now.
    case asking
    case denied
    /// This device has no camera.
    case unavailable

    static var current: CameraAccess {
        #if targetEnvironment(simulator)
            // It has none, and the screens have a replacement: `PhotoCamera.simulatedPicture`, `QrScanner`.
            return .granted
        #else
            guard AVCaptureDevice.default(for: .video) != nil else { return .unavailable }
            return switch AVCaptureDevice.authorizationStatus(for: .video) {
            case .authorized: .granted
            case .notDetermined: .asking
            default: .denied
            }
        #endif
    }

    static func ask() async -> CameraAccess {
        _ = await AVCaptureDevice.requestAccess(for: .video)
        return current
    }
}
