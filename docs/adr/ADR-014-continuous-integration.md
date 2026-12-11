# ADR-014: Continuous integration

- **Status:** Accepted
- **Date:** 2026-12-11

## Context
`main` must always build for all three clients (ADR-011: feature parity per commit). The repo is public,
so GitHub-hosted runners (including macOS) are free. There is no paid Apple Developer account yet.

## Decision
### GitHub Actions workflow "Checks" (`.github/workflows/checks.yml`), two jobs
| Job (check name) | Runner | Checks |
|---|---|---|
| `Android — build & test` | `ubuntu-latest` | Gradle wrapper validation, `assembleDebug`, `testAndroidHostTest` (commonTest of every KMP module on the JVM), `jvmTest` (kernel) |
| `iOS — build & test` | `xcode-27` | `iosSimulatorArm64Test`, `xcodebuild` of PlazaCompose and PlazaSwiftUI for the simulator |

- Triggers: every pull request and pushes to `main`. A newer push cancels the outdated PR run.
- `permissions: contents: read` (least privilege).
- Caches: Gradle User Home via `gradle/actions/setup-gradle@v6` (written only from `main`, read-only on PRs),
  `~/.konan` via `actions/cache`.
- iOS builds are **unsigned simulator builds** (`CODE_SIGNING_ALLOWED=NO`, `ARCHS=arm64`) — no Apple account needed.
- **Branch protection** on `main`: both jobs are required checks; merge only via PR.
- **Naming:** workflow and job names say what happens in plain words — they are what a PR shows as check names
  (`Checks / Android — build & test`). Files are named after their trigger/purpose.
- **Dependabot** updates GitHub Actions weekly. Gradle dependencies are updated manually because Kotlin is pinned
  to SKIE / Koin Compiler Plugin support.

### Next (separate PRs)
- Quality gates: Detekt, ktlint (Spotless), SwiftLint, gitleaks (secret scanning — needed before Firebase).
- Firebase App Distribution of Android builds from `main` (ADR on Firebase).

## Alternatives
- **Bitrise / Codemagic** — better mobile UX (signing, device farms), but another service and account;
  GitHub Actions is enough for build + test and keeps everything in the repo.
- **One macOS job for everything** — simpler, but slower and wastes macOS minutes on work Linux does faster.

## Consequences
- No device/UI tests yet (emulator/simulator runs come with UI tests).
- `setup-gradle@v6` caching is a closed-source component under Gradle's Terms of Use; acceptable for this project.
