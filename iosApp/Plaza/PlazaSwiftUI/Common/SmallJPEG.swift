import ImageIO
import UIKit

/// The picture in `file`, small enough for the server; `nil` when this device can't read it. Drawn anew: upright, on white
/// where it was transparent, and without the file's metadata, such as the place.
nonisolated func smallJPEG(from file: Data, maxSide: Int, maxBytes: Int) -> Data? {
    // Reads the file at the smaller size: a whole photo of 48 megapixels takes two hundred megabytes.
    let options: [CFString: Any] = [
        kCGImageSourceCreateThumbnailFromImageAlways: true,
        kCGImageSourceCreateThumbnailWithTransform: true,
        kCGImageSourceThumbnailMaxPixelSize: maxSide,
    ]
    guard
        let source = CGImageSourceCreateWithData(file as CFData, nil),
        let picture = CGImageSourceCreateThumbnailAtIndex(source, 0, options as CFDictionary)
    else { return nil }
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
