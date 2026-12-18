# ADR-011: Repository & tooling

- **Status:** Accepted
- **Date:** 2026-12-10

## Decision
### Repository
- Public from day one: `github.com/patrikstar/plaza-kmp-superapp`, license **Apache-2.0**.
- **No secrets in the repo:** `local.properties`, `.env*`, keystores, provisioning profiles are git-ignored; a secret scanner (gitleaks) will run in CI.
- Commits use the GitHub noreply email.
- ADRs live in `docs/adr/` and are part of the codebase.

### Workflow
- **Trunk-based**: `main` always builds; each step is a short-lived branch merged via PR (CI on PRs once added).
- **Conventional Commits**: `feat(scope): …`, `fix: …`, `build: …`, `docs(adr): …`, `chore: …`.
- **Feature parity per commit** (added 2026-12-11): every feature commit/PR ships on all three clients — Android (Compose), iOS-Compose and iOS-SwiftUI — so no client lags behind and the Compose-vs-SwiftUI comparison is reviewed together. *Relaxed 2026-12-18:* for speed, features ship Android-first; iOS-Compose must keep building, iOS-SwiftUI is deferred and caught up later on the same shared core.

### Development environment (macOS, Apple Silicon)
- Kotlin/Gradle: **Android Studio** (latest stable) + Kotlin Multiplatform IDE plugin; Gradle JDK = bundled JBR 21.
- Swift: **Xcode** (JetBrains is discontinuing Swift IDE support in the KMP plugin; Swift is edited in Xcode).
- CLI: Homebrew, git, GitHub CLI.
- Later: SwiftLint (Swift code), Docker/OrbStack (server stage).

### Xcode / Kotlin compatibility
- Xcode 27.2 with Kotlin 2.4.20 (which bundles the iOS 26.4 SDK bindings). JetBrains reports no problems with this combination in internal testing; Kotlin 2.5.0 brings Xcode 27 SDK bindings.
- The "Xcode version too high" warning is suppressed with `kotlin.apple.xcodeCompatibility.nowarn=true` (documented in `gradle.properties`).
- Upgrade to Kotlin 2.5 once SKIE and the Koin Compiler Plugin support it (ADR-006, ADR-007).
