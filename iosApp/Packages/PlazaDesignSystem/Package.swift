// swift-tools-version: 6.0
// Swift 6 language mode: strict concurrency checking (data races are compile errors).

import PackageDescription

/// SwiftUI side of the Plaza design system (ADR-010).
/// `Sources/PlazaDesignSystem/Generated` is written by `./gradlew generateDesignTokens` — do not edit by hand.
let package = Package(
    name: "PlazaDesignSystem",
    platforms: [.iOS(.v17)],
    products: [
        .library(name: "PlazaDesignSystem", targets: ["PlazaDesignSystem"]),
    ],
    targets: [
        .target(
            name: "PlazaDesignSystem",
            resources: [
                // Asset catalog: compiled by Xcode; light/dark colors switch automatically.
                .process("Generated/Colors.xcassets"),
                // Fonts copied as-is into the package bundle (registered at runtime, see PlazaFonts).
                .copy("Generated/Fonts"),
            ]
        ),
    ]
)
