import Foundation

/// A picked photo as two JPEGs, small enough for the server (ADR-050).
nonisolated struct SmallPhoto: Sendable {
    let full: Data
    let preview: Data

    /// `nil` when the file is not a picture this device can read.
    init?(file: Data) {
        guard
            let full = smallJPEG(from: file, maxSide: 1600, maxBytes: 1_000_000),
            let preview = smallJPEG(from: file, maxSide: 400, maxBytes: 100_000)
        else { return nil }
        self.full = full
        self.preview = preview
    }
}
