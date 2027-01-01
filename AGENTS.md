# AGENTS.md

Plaza — Kotlin Multiplatform fintech super-app sample (mini-app Split first, money is simulated). Three clients on
one Kotlin core: Android (Compose), iOS-Compose, iOS-SwiftUI. Decisions: `docs/adr/` — read the ADRs of the area
you touch; if a change contradicts one, propose an ADR amendment first. Directories have their own `AGENTS.md`.

## Git & PRs
- Agents run no write git commands: read-only git only (`--no-optional-locks`); hand over write commands to run.
- Close Xcode before `git switch` / `merge` / `pull`.
- No tool or assistant attribution anywhere (trailers, PR bodies, code, docs).
- Conventional Commits; short-lived branch per step. `gh pr create --draft --fill`, then `gh pr ready`.
  iOS checks run on PRs only with label `ios-checks`.
- Feature parity (ADR-011) is relaxed since 2026-12-18: features ship on Android first; iOS-Compose must
  keep building (shared Compose UI); iOS-SwiftUI is deferred and caught up later.
- No secrets in git.

## Build
- Comments: KDoc for the public contract; other comments only say *why* (a constraint, an ADR). If a comment
  explains *what*, rename or extract instead (named type, constant, function).
- Kotlin warnings fail JVM/Android compilations: fix them, don't suppress without a reason in a comment.
- Versions only in `gradle/libs.versions.toml`; no alias may be a prefix of another (use camelCase).
  Kotlin, SKIE and the Koin Compiler Plugin are pinned together and upgraded by hand.
- New modules use `plaza.*` convention plugins (`build-logic/`) and go into `settings.gradle.kts`.
- New screens: `./gradlew newScreen -Pfeature=<f> -Pname=<Name>` (`docs/guides/new-screen.md`).

```sh
./gradlew assembleDebug testAndroidHostTest jvmTest   # Android build + all commonTest on JVM
./gradlew :<module>:testAndroidHostTest               # one module
./gradlew :tests:architecture:test                    # layer rules as Konsist tests (ADR-003/004/007)
./gradlew :app:android:testDebugUnitTest              # main flows through the real app on Robolectric (ADR-049), not in CI
./gradlew :tests:screenshots:verifyRoborazziDebug     # screenshots of every @Preview, not in CI; record… after a UI change
./gradlew :server:app:check :server:accounts:check :server:auth:check :server:chat:check :server:delivery:check :server:kyc:check :server:loans:check :server:marketplace:check :server:split:check :server:subscriptions:check :server:tickets:check :server:transfers:check         # server tests; the first needs Docker (docs/guides/run-server.md)
./gradlew ktlintFormat ktlintCheck :app:android:lintDebug   # code style (.editorconfig) + Android Lint
./gradlew iosSimulatorArm64Test                       # commonTest on iOS simulator
scripts/ci/build-ios-app.sh PlazaSwiftUI Debug        # also PlazaCompose; same as CI
```

## Layers (ADR-003/004)
UI → presentation → domain → kernel; data → domain, contract, kernel. Presentation never sees data/contract.
These rules are tests in `tests/architecture` (Konsist); a new rule goes there too.
Server (`server/*`, ADR-032) sees only kernel and `contract` modules; apps never see the server.
Only assemblers (`app/android`, `umbrella/*`, `server/app`) know implementations and list Koin modules. Use cases only if they
contain logic. Before handing over: run touched modules' tests, update ADRs/docs, say which clients are covered.
