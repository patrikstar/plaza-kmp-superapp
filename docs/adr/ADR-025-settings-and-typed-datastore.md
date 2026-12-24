# ADR-025: Settings and the typed DataStore

- **Status:** Accepted (the default currency follows the country of residence until the user chooses one:
  [ADR-044](ADR-044-country-of-residence.md); Amendment 1: the language in SwiftUI, 2026-12-24)
- **Date:** 2026-12-19
- **Refines:** [ADR-004](ADR-004-module-map.md) (`core:datastore`, the first feature `api` module),
  [ADR-009](ADR-009-error-handling.md) (runtime language switch), [ADR-010](ADR-010-design-system.md) (theme),
  [ADR-021](ADR-021-sign-in-email-password-otp.md) (sign-out), [ADR-022](ADR-022-super-app-home-and-mini-app-registry.md)
  (Home's app bar), [ADR-023](ADR-023-exchange-rates-and-network-client.md) (default base currency)
- **Pulls forward from M2:** the preferences part of persistence (ROADMAP).

## Context
M3 asks for Settings as a platform feature (not a mini-app): theme, language, default currency, sign-out. Settings
only make sense if they survive a restart, so they need storage before the M2 database. The language switch at
runtime was promised by ADR-009, but every string was English.

### Storage
1. **Typed DataStore (`DataStore<T>`) with a Protocol Buffers file, written by kotlinx-serialization-protobuf** —
   chosen. The multiplatform form of Proto DataStore: one typed object, atomic `updateData`, field numbers as the
   file format. No extra Gradle plugin; the same `@Serializable` as the network DTOs. Its `ProtoBuf` format is still
   `@ExperimentalSerializationApi` (one opt-in, in `core:datastore` and the stored class).
2. Typed DataStore with Square Wire — a real `.proto` file and generated classes, but another plugin and code
   generation for every target; the newest release found was 6.0.0-alpha02.
3. Preferences DataStore — key-value pairs, no schema; types and defaults scattered over keys.
4. In memory until M2 — nothing survives a restart.

Google's Proto DataStore (`protobuf-javalite`) runs only on the JVM, so it can't serve iOS.

### Where Settings opens
1. **A gear in Home's app bar, one back stack** — chosen; ADR-022's single stack stays.
2. Bottom tabs (Home / Settings) with a stack per tab (ADR-008's target) — waits until a tab has more content.

### Language switch
Compose resources choose strings by the platform's current locale, which no CompositionLocal controls.
1. **Switch the platform locale and rebuild the UI under a new key** — chosen. Android: `Locale.setDefault` and a
   `LocalConfiguration` copy with the locale; iOS: `AppleLanguages` in the app's defaults (iOS's per-app language).
   The back stack survives (the `Navigator` lives outside the composition); ViewModels of open screens restart.
2. Android's per-app language API (`AppCompatDelegate.setApplicationLocales`) — recreates the Activity and keeps
   ViewModels, but needs AppCompat and an `AppCompatActivity`, stores the language itself (a second source of truth),
   and has no iOS-Compose counterpart.

## Decision
- **`core:datastore`**: `DataStoreDirectory` (bound by each assembler: `filesDir/datastore` on Android, Application
  Support on iOS), `ProtoBufSerializer<T>` (an unreadable file is a `CorruptionException`) and
  `DataStoreDirectory.protoDataStore(fileName, serializer, scope)`, which replaces a corrupted file with the default.
  One DataStore per file for the life of the app (a Koin `single`). DataStore 1.3.0 (`datastore-core-okio`), Okio.
- **Stored schema**: `@Serializable` classes with `@ProtoNumber` on every field and a default for each. Numbers are
  the format: never reused or renumbered. Enums are stored as explicit stable codes; an unknown code (from a newer
  version) reads as the default. A test pins the bytes of a known value.
- **`feature/settings`**, a platform feature:
  - `api`: `AppSettings` (theme `System/Light/Dark`, language `System/English/Ukrainian`, default currency from
    `UAH/EUR/USD`, the currencies every mini-app supports) and the read-only `AppSettingsSource`. Other features and
    the shell use only this module (ADR-004). The Konsist domain rule now allows `.api` imports.
  - `domain`: `SettingsRepository : AppSettingsSource` with one setter per setting, returning `Outcome`.
  - `data`: `DataStoreSettingsRepository` over `settings.pb`; `updateData` is DataStore's atomic read-modify-write.
  - `presentation`: `SettingsRoute.Settings`, `SettingsViewModel`. A choice is saved at once (no Save button).
    `SignOut` is a `fun interface` the app graph implements: `AuthRepository.signOut()`, then the back stack
    becomes `AuthRoute.SignIn`.
  - `ui`: one screen with three radio sections and a Sign out button. Language names are shown in themselves
    ("English", "Українська").
- **Home**: `HomeIntent.SettingsClicked` calls `OpenSettings`, implemented by the app graph (Home knows no other
  feature, like `PostSignInNavigation`). `PlazaScreenScaffold` gets an `actions` slot.
- **Shell**: `PlazaApp` reads `AppSettingsSource`, draws nothing until the first value (under the splash screen, so
  no flash of the wrong theme), applies the theme to `PlazaTheme` and the language through `ProvideAppLanguage`, and
  reports the drawn theme so Android's system bar icons match it.
- **Default currency**: the Exchange rates base starts on it until the user picks one in the sheet (the pick lasts
  for the session); a new Split group preselects it unless the user already chose.
- **Ukrainian** (`values-uk`) for every Compose string; a new string needs both files.

## Consequences
- `AuthRepository.signOut()` exists; the session itself is still in memory (M2).
- The SwiftUI client gets its Settings screen and strings in the SwiftUI catch-up; its graph already contains the
  settings modules and binds a `DataStoreDirectory`.
- iOS-Compose's language switch writes `AppleLanguages`, so the choice is also visible in iOS Settings for the app.
  Not checked on a device yet (iOS builds are paused, Android-first).
- Changing the language restarts the ViewModels of open screens; acceptable for a rare action made on Settings.

## Amendment 1 (2026-12-24): the language in SwiftUI

### Options
1. **Open the app's page in the iOS settings, which has a language for each app** — chosen. iOS restarts the app, so every text is
   in the new language, also those of the system: the keyboard's buttons, date pickers, accessibility.
2. Write `AppleLanguages` and ask the user to restart the app: iOS apps can't restart themselves.
3. Swap the strings of `Bundle.main` while the app runs: replaces the bundle's class at runtime, which Apple doesn't support, and
   the system's texts stay in the old language.

### Decision
- The Language row shows the app's current language and opens the iOS settings. The stored `AppSettings.language` stays `System`
  in this client.
- iOS shows that setting only to people with two or more languages on the device. `UIPrefersShowingLanguageSettings` in
  `Info.plist` should show it to everybody; Apple's reference doesn't describe the key, so check it on a device.
- The theme and the default currency are menus in their rows, as in Apple's apps, instead of sheets.
