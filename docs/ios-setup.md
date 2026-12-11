# iOS project setup

How `iosApp/Plaza/Plaza.xcodeproj` was created and wired to Kotlin (ADR-012), with **Xcode 27.2**.
Kept as a reference — and as a checklist if the project ever has to be recreated.

## Layout

```
iosApp/
├── Plaza/
│   ├── Plaza.xcodeproj/
│   │   ├── project.xcproj            Xcode 27 text project format (readable diffs)
│   │   └── xcshareddata/xcschemes/   shared schemes (committed; CI needs them)
│   ├── PlazaCompose/                 target: shared Compose UI (Kotlin framework SharedCompose)
│   └── PlazaSwiftUI/                 target: native SwiftUI (step 6.4b)
└── Packages/
    └── PlazaDesignSystem/            local Swift package: generated tokens + SwiftUI components (step 6.4b)
```

## 1. Create and save the project

Xcode 27 opens a new **untitled** project immediately (target `MyApp`, no options dialog); name and location
are chosen on the first save.

1. **File → New → Project…** (⇧⌘N) → iOS → **App**.
2. **⌘S**. Save As: `Plaza`, folder: `iosApp/`. **Uncheck** "Create Git repository" (the repo already exists).
   In **Rename Target** type `PlazaCompose` — renames the target and its source folder.
   Result: `iosApp/Plaza/Plaza.xcodeproj` + `iosApp/Plaza/PlazaCompose/`.

## 2. Target PlazaCompose → General

The template is multiplatform; restrict it to what the Kotlin framework is built for.

- **Supported Destinations:** remove Mac and Apple Vision → iPhone, iPad only.
- **Minimum Deployments:** iOS **17.0** (SwiftUI target needs `@Observable`; keep both targets equal).
- **Display Name:** `Plaza Compose` (both apps are distinguishable on the home screen). App Category: Finance.

## 3. Target PlazaCompose → Build Settings (All, Combined)

| Setting | Value | Why |
|---|---|---|
| Product Bundle Identifier | `io.github.patrikstar.plaza.compose` | The template uses a `devplaceholder.$(…)` formula that is read-only in General; set it here |
| Base SDK (`SDKROOT`) | iOS | Template uses `auto` |
| User Script Sandboxing | **No** | Since Xcode 15 scripts are sandboxed and can't run Gradle or read the repo |
| Framework Search Paths | `$(SRCROOT)/../../umbrella/sharedCompose/build/xcode-frameworks/$(CONFIGURATION)/$(SDK_NAME)` | Where Gradle puts the framework for the current configuration and SDK |
| Other Linker Flags | two entries, **in this order**: `-framework`, `SharedCompose` | Option + its argument. One entry `-framework SharedCompose` gets quoted as a single argument and breaks linking |

Target-level values override project-level ones (shown in **bold** in Build Settings), like module config over `allprojects {}`.
`$(SRCROOT)` is the folder containing `Plaza.xcodeproj` (`iosApp/Plaza`), so `../..` is the repo root.

## 4. Run Script build phase: build Kotlin before Swift

**Build Phases → + → New Run Script Phase**, rename to **"Compile Kotlin Framework"**, **drag it above
"Compile Sources"**, uncheck **"Based on dependency analysis"**:

```sh
if [ "YES" = "$OVERRIDE_KOTLIN_BUILD_IDE_SUPPORTED" ]; then
  echo "Skipping Gradle build: the IDE (KMP plugin) builds the framework itself"
  exit 0
fi
cd "$SRCROOT/../.."
./gradlew :umbrella:sharedCompose:embedAndSignAppleFrameworkForXcode
```

`embedAndSignAppleFrameworkForXcode` reads Xcode's environment (configuration, SDK, architectures), builds only
the matching Kotlin target, and copies Compose resources (fonts) into the app bundle.

If the build fails with "Unable to locate a Java Runtime" (Xcode doesn't load your shell profile), prepend:

```sh
if [ -z "$JAVA_HOME" ]; then
  export JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home"
fi
```

## 5. Info.plist key required by Compose

**Info → Custom … Target Properties → right-click → Add Row**:
`CADisableMinimumFrameDurationOnPhone` = **YES** (Boolean) — enables 120 Hz on ProMotion; Compose checks it at startup.

Xcode creates `PlazaCompose/Info.plist` for custom keys, merges it with the generated plist
(`INFOPLIST_FILE` + `GENERATE_INFOPLIST_FILE`) and excludes it from bundle resources automatically
(`membership-exceptions` in `project.xcproj`) — otherwise "Multiple commands produce Info.plist".

## 6. Swift code

- `PlazaCompose/ContentView.swift` — `ComposeView: UIViewControllerRepresentable` returning
  `MainViewControllerKt.MainViewController()`, shown with `.ignoresSafeArea()` (Compose handles insets).
- `PlazaCompose/MyApp.swift` — `@main struct PlazaComposeApp: App`.
- Template's `#Preview` and `#Playground` (`import Playgrounds`) removed: previews can't run the Kotlin framework,
  and Playgrounds API requires a newer deployment target than iOS 17.

## 7. Shared scheme

**Product → Scheme → Manage Schemes… → PlazaCompose → Shared ✓**. Creates
`Plaza.xcodeproj/xcshareddata/xcschemes/PlazaCompose.xcscheme` (committed). Auto-created schemes live in
`xcuserdata` (git-ignored) and would not exist on CI.

Xcode 27 quirk: ticking **Shared** is not enough — the `.xcscheme` file is written to disk only after the scheme
is opened once via **Edit Scheme…** and closed. Also disable **Autocreate schemes** in Manage Schemes
(stored in `project.xcworkspace/xcshareddata/WorkspaceSettings.xcsettings`, committed), so new targets don't
spawn private duplicates.

## 8. Run

Scheme **PlazaCompose**, an iPhone simulator → **⌘R**. The first build compiles Kotlin/Native for the simulator
(minutes); later builds are incremental. Gradle output: Report navigator (⌘9) → phase "Compile Kotlin Framework".

## 9. Target PlazaSwiftUI (native SwiftUI)

1. **File → New → Target… → iOS → App**, Interface **SwiftUI**, Product Name `PlazaSwiftUI`, no tests.
   Xcode adds a synchronized folder `PlazaSwiftUI/` and a scheme (make it **Shared**, then **Edit Scheme…** once — see §7).
2. **General**: Minimum Deployments **iOS 17.0**, App Category **Finance**.
3. **Build Settings** (the bundle id is read-only in General on Xcode 27):
   - `PRODUCT_BUNDLE_IDENTIFIER` = `io.github.patrikstar.plaza.swiftui`
   - `INFOPLIST_KEY_CFBundleDisplayName` (**Bundle Display Name**) = `Plaza SwiftUI`
4. **PROJECT** level → `IPHONEOS_DEPLOYMENT_TARGET` = **17.0** (Xcode creates it with the newest point release;
   new targets inherit the project value).

No Kotlin yet: the SwiftUI target does not link a Kotlin framework until the shared presentation layer exists
(`umbrella/shared` + SKIE, ADR-006).

## 10. Local Swift package PlazaDesignSystem

`iosApp/Packages/PlazaDesignSystem` — generated tokens (`Generated/`, written by `./gradlew generateDesignTokens`,
committed so Xcode builds without Gradle) + hand-written SwiftUI components (`Theme/`, `Components/`).

**File → Add Package Dependencies… → Add Local…** → select the package folder → **Add Package**.
In "Choose Package Products", click **None** in the *Add to Target* column and pick **PlazaSwiftUI**
(not PlazaCompose — the Compose app uses the Kotlin design system).
Result in `project.xcproj`: a `packages` entry with a relative path and `package-product-members` on the target.

Fonts: Info.plist (`UIAppFonts`) can't reference a package's resource bundle, so the app calls
`PlazaFonts.register()` in `App.init()` (CoreText, process scope). Previews call it too.

## 11. Swift code (PlazaSwiftUI)

- `PlazaSwiftUIApp.swift` — `@main`, registers fonts, shows `CatalogView`.
- `CatalogView.swift` — SwiftUI twin of Compose `CatalogScreen`: `ScrollView` + `PlazaCard`, `AmountText`,
  `Button(...).buttonStyle(PlazaButtonStyle(...))`; background `Color.plazaBgCanvas.ignoresSafeArea()`
  (edge-to-edge background, content inside the safe area). Expense rows are single VoiceOver elements.

Run: scheme **PlazaSwiftUI** → **⌘R**. Dark mode in the simulator: **⌘⇧A**.

## 12. App icon (Icon Composer)

1. **Xcode → Open Developer Tool → Icon Composer → File → New.**
2. Drag `design/brand/icon-composer/dots.svg` and `center.svg` into the sidebar; keep them in **separate groups**
   (`center` on top) — Liquid Glass properties are set per group.
3. Select the document root → **Fill → Solid** `#4B4BE0`. Check Default / Dark / Mono at the bottom.
4. Save as `AppIcon`, then drag `AppIcon.icon` onto the project root in Xcode.
   Xcode copies it to `iosApp/Plaza/AppIcon.icon`; in the File inspector (⌥⌘1) → **Target Membership** add both targets.
5. Delete the template `AppIcon` from `PlazaSwiftUI/Assets.xcassets` (name clash).
6. Both targets: `ASSETCATALOG_COMPILER_APPICON_NAME` = `AppIcon` (General → App Icons and Launch Screen).

## 13. Launch screen

- `iosApp/Plaza/Launch.xcassets` (both targets): `LaunchBackground` (light/dark canvas) + `LaunchLogo` (vector SVG).
- Each target's `Info.plist` has `UILaunchScreen` → `UIColorName`, `UIImageName`, `UIImageRespectsSafeAreaInsets = NO`.
- `INFOPLIST_KEY_UILaunchScreen_Generation` removed: it generates an empty (white) launch screen.
- PlazaSwiftUI got its own `Info.plist` (`INFOPLIST_FILE`), excluded from resources via `membership-exceptions`.
- Testing: delete the app first; if the old screen persists, **Device → Restart**.

## 14. PlazaSwiftUI ↔ Kotlin (`umbrella/shared` + SKIE)

Same wiring as PlazaCompose (§3–4), different framework:
- Run Script "Compile Kotlin Framework" → `./gradlew :umbrella:shared:embedAndSignAppleFrameworkForXcode`.
- `FRAMEWORK_SEARCH_PATHS` = `$(SRCROOT)/../../umbrella/shared/build/xcode-frameworks/$(CONFIGURATION)/$(SDK_NAME)`,
  `OTHER_LDFLAGS` = `-framework Shared`, `ENABLE_USER_SCRIPT_SANDBOXING` = NO.
- App start: `KoinInitKt.doInitKoin()` in `PlazaSwiftUIApp.init()`.
- Screens: `@Observable` model owns a `ScreenViewModelStore`, gets the ViewModel from `ViewModels.shared.…`,
  collects flows with `for await` in `.task {}`, clears the store in `deinit` (ADR-005).
- Strings: `PlazaSwiftUI/Localizable.xcstrings` (String Catalog); keys are extracted from `Text("…")` on build.
