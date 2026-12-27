import ImageIO
import UIKit

/// A picked photo as two JPEGs, small enough for the server (ADR-050).
nonisolated struct SmallPhoto: Sendable {
    let full: Data
    let preview: Data

    /// `nil` when the file is not a picture this device can read.
    init?(file: Data) {
        guard
            let source = CGImageSourceCreateWithData(file as CFData, nil),
            let full = smallJPEG(from: source, maxSide: 1600, maxBytes: 1_000_000),
            let preview = smallJPEG(from: source, maxSide: 400, maxBytes: 100_000)
        else { return nil }
        self.full = full
        self.preview = preview
    }
}

/// Drawn anew: upright, on white where it was transparent, and without the file's metadata, such as the place.
private nonisolated func smallJPEG(from source: CGImageSource, maxSide: Int, maxBytes: Int) -> Data? {
    // Reads the file at the smaller size: a whole photo of 48 megapixels takes two hundred megabytes.
    let options: [CFString: Any] = [
        kCGImageSourceCreateThumbnailFromImageAlways: true,
        kCGImageSourceCreateThumbnailWithTransform: true,
        kCGImageSourceThumbnailMaxPixelSize: maxSide,
    ]
    guard let picture = CGImageSourceCreateThumbnailAtIndex(source, 0, options as CFDictionary) else { return nil }
    let bounds = CGRect(x: 0, y: 0, width: picture.width, height: picture.height)
    let format = UIGraphicsImageRendererFormat()
    // Pixels, not the points of this screen.
    format.scale = 1
    format.opaque = true
    let small = UIGraphicsImageRenderer(size: bounds.size, format: format).image { context in
        UIColor.white.setFill()
        context.fill(bounds)
        UIImage(cgImage: picture).draw(in: bounds)
    }
    // From the best to the first one that makes the file small enough; for almost any photo that is the first.
    return [0.85, 0.7, 0.55, 0.4, 0.25].lazy
        .compactMap { small.jpegData(compressionQuality: $0) }
        .first { $0.count <= maxBytes }
}
