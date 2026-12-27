import PlazaDesignSystem
import Shared
import SwiftUI

/// A photo from our server — the twin of Compose `PlazaPhoto`. A muted box until it is there, and for good when it can't be
/// loaded. It fills the frame it is given.
struct PlazaPhoto: View {
    let url: String
    /// `nil` when the text next to it says it all.
    var label: Text?
    var contentMode = ContentMode.fill

    @State private var picture: UIImage?

    init(url: String, label: Text? = nil, contentMode: ContentMode = .fill) {
        self.url = url
        self.label = label
        self.contentMode = contentMode
        // Without this a photo that is in memory would still blink when it scrolls in.
        _picture = State(initialValue: PictureCache.picture(url))
    }

    var body: some View {
        PhotoBox(picture: picture, label: label, contentMode: contentMode)
            .task(id: url) {
                picture = PictureCache.picture(url)
                if picture == nil { picture = await PictureCache.load(url) }
            }
    }
}

/// A picture, or its place.
struct PhotoBox: View {
    let picture: UIImage?
    let label: Text?
    var contentMode = ContentMode.fill

    var body: some View {
        // The box decides about the size: a picture that fills it would otherwise be as big as it needs to be.
        Color.plazaSurfaceMuted
            .overlay {
                if let picture {
                    Image(uiImage: picture)
                        .resizable()
                        .aspectRatio(contentMode: contentMode)
                }
            }
            .clipped()
            .contentShape(Rectangle())
            .accessibilityElement(children: .ignore)
            .accessibilityLabel(label ?? Text(verbatim: ""))
            .accessibilityAddTraits(.isImage)
            .accessibilityHidden(label == nil)
    }
}

/// The decoded pictures. The system takes memory back from it when there is little; the files stay on the device
/// (Kotlin's `ServerImages`).
enum PictureCache {
    private static let pictures = NSCache<NSString, UIImage>()

    static func picture(_ url: String) -> UIImage? {
        pictures.object(forKey: url as NSString)
    }

    static func load(_ url: String) async -> UIImage? {
        // No address: the listing is gone. Throws only when the task is cancelled.
        guard !url.isEmpty, let file = try? await Pictures.shared.read(url: url) else { return nil }
        // Decoded here, and not on the main thread when it is drawn first.
        guard let picture = await UIImage(data: file)?.byPreparingForDisplay() else { return nil }
        pictures.setObject(picture, forKey: url as NSString)
        return picture
    }

    static func clear() {
        pictures.removeAllObjects()
    }
}
