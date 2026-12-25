# ADR-049: Android UI tests and screenshot tests

- **Status:** Accepted
- **Date:** 2026-12-25
- **Refines:** [ADR-014](ADR-014-continuous-integration.md) (what CI runs), [ADR-010](ADR-010-design-system.md) (previews)

## Context
Logic, ViewModels and layers have tests, the UI had none: a button that does nothing, or a screen that lost its padding, was
found by hand. CI on Android has to stay fast, and there were already 172 `@Preview`s.

### Screenshots
1. **Roborazzi on Robolectric** — chosen. Stable releases, tested with our AGP line, makes a test of every `@Preview`.
2. Paparazzi — also without an emulator, but the version for new AGP is an alpha, and it only takes pictures.
3. Compose Preview Screenshot Testing (Google) — the least code, but alpha: its plugin is deprecated in favor of AGP test
   suites, which are experimental.

### Main flows
1. **Compose UI Test on Robolectric** — chosen. The real app on the JVM, a second or two per flow.
2. An emulator — closest to a phone, but minutes slower, and it fails now and then for no reason. Can be added later
   without changing the first.

### In CI
1. **Neither, both run by hand** — chosen for now: the checks of a pull request stay short.
2. The main flows in CI: a broken flow can't be merged, for a longer Android job and a cached Android image of about 200 MB.

## Decision
### Main flows: `app/android/src/test`
- `./gradlew :app:android:testDebugUnitTest`, before handing over a change to a flow or to navigation.
- `MainFlowsTest` starts the real `MainActivity` with the real Koin graph, navigation and database, and uses the demo
  (ADR-040): no server, no network, no fakes of our own code.
- One test per flow that matters to a user, not per screen: rules and states are covered by the ViewModel tests.
- `InMemoryAndroidKeyStore` stands in for the Android Keystore, which Robolectric 4.18 lacks. 4.19 brings one: remove ours then.
- The first run downloads Robolectric's Android image into `~/.m2` (about 200 MB).

### Screenshots: `tests/screenshots`
- `./gradlew :tests:screenshots:recordRoborazziDebug` writes a picture of every `@Preview`, also private ones, into
  `tests/screenshots/screenshots`; `verifyRoborazziDebug` fails when one differs, `compareRoborazziDebug` makes the diff images.
- The pictures are committed, so a pull request shows what changed.
- Drawn at half the density: readable, and less than half the size in git.
- The module is an Android library, not a KMP one: CI runs `testAndroidHostTest` in every module that has it.
- A new preview is a new screenshot test. A new `ui` module is added to the dependencies of `tests/screenshots`.

## Consequences
- Nothing stops a pull request that breaks a flow or a screenshot: whoever changes the UI runs both.
- CI calls its test tasks by name (`testAndroidHostTest`, `jvmTest`), which these modules don't have. `./gradlew test` or
  `check` in every module would start them.
- Robolectric draws Android 16 (SDK 36), the newest it supports, while the app targets 37.
- Not covered: the camera, biometrics, the keyboard, and how fast the app is. These need a device.
- Text is drawn a little differently on another operating system. Before screenshots go into CI (Linux), they have to be
  recorded there or compared with a tolerance.
- iOS: nothing yet; SwiftUI gets its tests with its next catch-up.
