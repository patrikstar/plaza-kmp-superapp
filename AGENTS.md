# AGENTS.md

Plaza — Kotlin Multiplatform fintech super-app sample (mini-app Split first, money is simulated). Three clients on
one Kotlin core: Android (Compose), iOS-Compose, iOS-SwiftUI. Decisions: `docs/adr/` — read the ADRs of the area
you touch; if a change contradicts one, propose an ADR amendment first. Directories have their own `AGENTS.md`.

## Working with the owner
- Chat in Russian; code, comments, commits, docs in English. Don't assume the owner is Russian or lives in Russia.
- Design choices: options with trade-offs first, owner decides, then implement.
- Owner is strong in Kotlin, newer to Swift/Xcode: explain iOS in detail, Xcode work one step at a time.
- Check the latest stable version before adding or upgrading a dependency.

## Git & PRs
- Owner runs all write git commands; agents use read-only git with `--no-optional-locks` and hand over commands.
- Close Xcode before `git switch` / `merge` / `pull`.
- Commits authored by the owner only; no tool or assistant attribution anywhere (trailers, PR bodies, code, docs).
- Conventional Commits; short-lived branch per step. `gh pr create --draft --fill`, then `gh pr ready`.
  iOS checks run on PRs only with label `ios-checks`.
- Feature parity (ADR-011): every feature ships on all three clients in one PR.
- No secrets in git.

## Build
- Versions only in `gradle/libs.versions.toml`; no alias may be a prefix of another (use camelCase).
  Kotlin, SKIE and the Koin Compiler Plugin are pinned together and upgraded by hand.
- New modules use `plaza.*` convention plugins (`build-logic/`) and go into `settings.gradle.kts`.
- New screens: `./gradlew newScreen -Pfeature=<f> -Pname=<Name>` (`docs/guides/new-screen.md`).

```sh
./gradlew assembleDebug testAndroidHostTest jvmTest   # Android build + all commonTest on JVM
./gradlew :<module>:testAndroidHostTest               # one module
./gradlew iosSimulatorArm64Test                       # commonTest on iOS simulator
scripts/ci/build-ios-app.sh PlazaSwiftUI Debug        # also PlazaCompose; same as CI
```

## Layers (ADR-003/004)
UI → presentation → domain → kernel; data → domain, contract, kernel. Presentation never sees data/contract.
Only assemblers (`app/android`, `umbrella/*`) know implementations and list Koin modules. Use cases only if they
contain logic. Before handing over: run touched modules' tests, update ADRs/docs, say which clients are covered.
