import CoreText
import Foundation

/// Registers the bundled Geist font faces.
///
/// An app declares its fonts in Info.plist (`UIAppFonts`), but fonts inside a Swift package live in the
/// package's own resource bundle, which Info.plist can't point to — so they are registered at runtime.
/// Compose Multiplatform does the equivalent for us when loading `Res.font.*`.
public enum PlazaFonts {

    /// Registers all bundled fonts once per process. Safe to call repeatedly (app start, previews).
    public static func register() {
        _ = registration
    }

    /// `static let` initializers run lazily and exactly once (thread-safe) — a Swift "dispatch once".
    private static let registration: Void = {
        for file in PlazaFontFiles.all {
            let name = (file as NSString).deletingPathExtension
            let ext = (file as NSString).pathExtension
            guard let url = Bundle.module.url(forResource: name, withExtension: ext, subdirectory: "Fonts") else {
                assertionFailure("Font \(file) is missing from the PlazaDesignSystem bundle")
                continue
            }
            var error: Unmanaged<CFError>?
            if !CTFontManagerRegisterFontsForURL(url as CFURL, .process, &error) {
                print("PlazaFonts: could not register \(file): \(String(describing: error?.takeRetainedValue()))")
            }
        }
    }()
}
