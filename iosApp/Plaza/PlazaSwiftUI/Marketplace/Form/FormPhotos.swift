import PhotosUI
import PlazaDesignSystem
import Shared
import SwiftUI

/// The first photo is the cover; a tap on another one makes it the cover.
struct FormPhotos: View {
    let state: ListingFormUiState
    /// Picked, and still being read.
    @Binding var picked: [PhotosPickerItem]
    let send: (any ListingFormIntent) -> Void

    static let tileSize: CGFloat = 112

    var body: some View {
        ScrollView(.horizontal) {
            HStack(spacing: PlazaSpacing.xs) {
                ForEach(Array(state.photos.enumerated()), id: \.element.id) { index, photo in
                    PhotoTile(photo: photo, number: index + 1, send: send)
                }
                if state.canAddPhotos { addTile }
            }
        }
        .scrollIndicators(.hidden)
        .task(id: picked) { await readPicked() }
    }

    /// The system's own picker: the app sees only what the user picks, so it asks for no permission.
    private var addTile: some View {
        // As many as a listing may have; Kotlin tells when there is less room.
        PhotosPicker(
            selection: $picked, maxSelectionCount: Int(state.maxPhotos), selectionBehavior: .ordered, matching: .images
        ) {
            VStack(spacing: PlazaSpacing.xs) {
                if picked.isEmpty { Image(systemName: "plus") } else { ProgressView() }
                Text("Add photos")
                    .plazaTextStyle(.caption)
                    .multilineTextAlignment(.center)
            }
            .foregroundStyle(Color.plazaTextPrimary)
            .padding(PlazaSpacing.xs)
            .frame(width: Self.tileSize, height: Self.tileSize)
            .background(
                Color.plazaSurfaceDefault, in: RoundedRectangle(cornerRadius: PlazaRadius.md, style: .continuous)
            )
        }
        .buttonStyle(.plain)
        .disabled(!picked.isEmpty)
    }

    private func readPicked() async {
        guard !picked.isEmpty else { return }
        var photos: [PickedPhoto] = []
        // One after another: a big photo takes a lot of memory while it is being read.
        for item in picked {
            guard let file = try? await item.loadTransferable(type: Data.self) else { continue }
            guard let photo = await Task.detached(operation: { SmallPhoto(file: file) }).value else { continue }
            photos.append(PickedPhoto(
                full: Kernel.shared.bytes(data: photo.full), preview: Kernel.shared.bytes(data: photo.preview)
            ))
        }
        // The screen is gone.
        guard !Task.isCancelled else { return }
        send(ListingFormIntentPhotosPicked(photos: photos, unreadable: Int32(picked.count - photos.count)))
        picked = []
    }
}

private struct PhotoTile: View {
    let photo: any FormPhoto
    let number: Int
    let send: (any ListingFormIntent) -> Void

    private var isCover: Bool { number == 1 }

    var body: some View {
        Button { send(ListingFormIntentCoverSelected(photoId: photo.id)) } label: { picture }
            .buttonStyle(.plain)
            // Not disabled: that would make the cover pale.
            .allowsHitTesting(!isCover)
            .accessibilityLabel(Text("Photo \(number)"))
            .accessibilityValue(isCover ? Text("Cover") : Text(verbatim: ""))
            .accessibilityHint(isCover ? Text(verbatim: "") : Text("Make it the cover"))
            .overlay(alignment: .bottomLeading) {
                if isCover {
                    Text("Cover")
                        .plazaTextStyle(.caption)
                        .foregroundStyle(Color.plazaTextPrimary)
                        .padding(.horizontal, PlazaSpacing.xs)
                        .background(Color.plazaSurfaceDefault, in: Capsule())
                        .padding(PlazaSpacing.xxs)
                        .accessibilityHidden(true)
                }
            }
            .overlay(alignment: .topTrailing) {
                Button { send(ListingFormIntentPhotoRemoved(photoId: photo.id)) } label: {
                    Image(systemName: "xmark")
                        .font(.caption.weight(.semibold))
                        .foregroundStyle(Color.plazaTextPrimary)
                        .frame(width: 24, height: 24)
                        .background(Color.plazaSurfaceDefault, in: Circle())
                        // 44 pt to tap, 24 to look at.
                        .frame(width: 44, height: 44)
                        .contentShape(Rectangle())
                }
                .buttonStyle(.plain)
                .accessibilityLabel(Text("Remove photo \(number)"))
            }
    }

    private var picture: some View {
        Group {
            switch onEnum(of: photo) {
            case .published(let photo): PlazaPhoto(url: photo.previewUrl)
            case .new(let photo): NewPhoto(photo: photo)
            }
        }
        .frame(width: FormPhotos.tileSize, height: FormPhotos.tileSize)
        .clipShape(RoundedRectangle(cornerRadius: PlazaRadius.md, style: .continuous))
    }
}

/// From the bytes that will go to the server.
private struct NewPhoto: View {
    let photo: FormPhotoNew
    @State private var picture: UIImage?

    var body: some View {
        PhotoBox(picture: picture, label: nil)
            .task(id: photo.id) { picture = UIImage(data: Kernel.shared.data(bytes: photo.picture.preview)) }
    }
}
