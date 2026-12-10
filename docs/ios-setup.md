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

## 8. Run

Scheme **PlazaCompose**, an iPhone simulator → **⌘R**. The first build compiles Kotlin/Native for the simulator
(minutes); later builds are incremental. Gradle output: Report navigator (⌘9) → phase "Compile Kotlin Framework".
