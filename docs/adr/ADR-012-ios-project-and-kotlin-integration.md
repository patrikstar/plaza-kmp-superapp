# ADR-012: iOS project & Kotlin framework integration

- **Status:** Accepted
- **Date:** 2026-12-10

## Context
Two iOS apps (Compose and SwiftUI, ADR-001) live in one Xcode project and consume Kotlin frameworks
(ADR-004: `umbrella/sharedCompose`, later `umbrella/shared`). The owner is strong in Kotlin and is learning Xcode.

## Decision
### Xcode project
- Created **by hand in Xcode** (not XcodeGen/Tuist): building it manually is the best way to learn targets,
  schemes, build phases and framework linking. Steps are documented in `docs/ios-setup.md`.
- Layout: `iosApp/Plaza/Plaza.xcodeproj` with targets `PlazaCompose` and `PlazaSwiftUI`; local Swift packages in `iosApp/Packages/`.
- **Xcode 27 text project format**: the project lives in `Plaza.xcodeproj/project.xcproj` — a readable, JSON-like file
  (targets, build settings, build-phase scripts line by line) instead of the opaque `project.pbxproj`. Combined with
  **synchronized folders** (files are not listed one by one), project changes are reviewable in PR diffs and merge conflicts are rare.
- The App template is multiplatform; it is restricted to iPhone/iPad (`SUPPORTED_PLATFORMS = iphoneos iphonesimulator`),
  because the Kotlin framework is built for iOS only.
- Shared schemes are committed (needed by CI). Minimum iOS 17 for both targets (`@Observable`).
- Bundle ids: `io.github.patrikstar.plaza.compose` / `.swiftui` (ADR-001).

### Kotlin integration
- **Direct integration**: a Run Script phase calls `./gradlew :umbrella:<name>:embedAndSignAppleFrameworkForXcode`
  before Swift compilation. One umbrella framework per app target.
- Alternatives rejected for now: XCFramework + generated Swift package (useful when iOS developers don't build Kotlin;
  adds a separate packaging step for a single developer), CocoaPods (being phased out in the ecosystem).
- **Static framework** (`isStatic = true`): linked at build time, faster app launch, nothing to embed.
- `ENABLE_USER_SCRIPT_SANDBOXING = NO` for targets running Gradle (Xcode 15+ sandboxes build scripts).
- `CADisableMinimumFrameDurationOnPhone = YES` in the Compose target's Info.plist (120 Hz on ProMotion; checked by Compose).

### Shared screen for both Compose hosts
- `app/catalog` (KMP + Compose): the component catalog used by the Android app and the iOS-Compose app.
- `umbrella/sharedCompose` exposes only `MainViewController()`; it depends on `app/catalog` and `core/designsystem`.

## Consequences
- First iOS build compiles Kotlin/Native (minutes); later builds are incremental.
- Xcode builds require the JDK/Gradle setup on the machine (fine for a single developer and CI on macOS).
- Revisit (XCFramework/SPM or Tuist) if the project grows or more people work on iOS only.
