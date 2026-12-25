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
- **Branch protection** on `main` (ruleset): the only required check is the gate job **`Checks passed`**
  (needs all jobs; green if each succeeded or was skipped). Jobs can change without touching the ruleset.
- **Fewer runs** (added 2026-12-11, after measuring: warm runs take ~1 min Android / ~4 min iOS; waiting for a macOS
  runner and cold caches dominated):
  - draft PRs run nothing; checks start on `ready_for_review`;
  - job `Detect changes` (`scripts/ci/detect-changes.sh`) skips platforms a PR doesn't touch: docs → none,
    `app/android/` → Android, `iosApp/` → iOS, anything else → both; `main` always checks everything;
  - **iOS on PRs only with the label `ios-checks`** (added 2026-12-14): waiting for a macOS runner made every PR
    slow. Without the label `Detect changes` turns the iOS job off (skipped = passed for the gate); with it, iOS
    blocks merging as before. Pushes to `main` always run iOS. Trade-off: an iOS break can land on `main` and is
    seen only after the merge — acceptable for a solo project, and the label is there for risky iOS changes.
    The trigger also listens to `labeled`/`unlabeled`; adding any label re-runs Checks (cheap with warm caches).
  - workflow-level `paths:` filters are NOT used: a required check that never starts blocks the PR forever.
- **Naming:** workflow and job names say what happens in plain words — they are what a PR shows as check names
  (`Checks / Android — build & test`). Files are named after their trigger/purpose.
- **Dependency updates: manual Renovate** (decided 2026-12-11, replaces Dependabot): workflow "Update dependencies"
  (`workflow_dispatch` only) runs self-hosted Renovate for GitHub Actions, the version catalog and the Gradle
  wrapper; grouped minor/patch PR, separate major PRs; Kotlin / SKIE / Koin Compiler Plugin excluded (upgraded
  together by hand). Needs secret `RENOVATE_TOKEN` (classic PAT `public_repo` + `workflow`): PRs created with
  `GITHUB_TOKEN` don't trigger workflows, so required checks would never run. Dependabot *alerts* stay on.

### On-demand and post-merge builds (added 2026-12-11)
Build logic lives once; entry-point workflows only parse their trigger. Usage: [`docs/ci.md`](../ci.md).
- `.github/actions/setup-kmp` (composite action): JDK, Gradle (cache written only when explicitly allowed),
  Kotlin/Native cache. `scripts/ci/build-ios-app.sh`: the one `xcodebuild` invocation.
- `reusable-build-android.yml` / `reusable-build-ios.yml` (`workflow_call`): build and upload artifacts
  (APK; zipped simulator `.app`, installable with `xcrun simctl install`).
- **Build on PR comment** — `issue_comment` `/build [platform] [type]`. Security (public repo, "pwn request"):
  only OWNER/MEMBER/COLLABORATOR; PR head SHA resolved once; builds get read-only token, no secrets, never write
  the Gradle cache (cache poisoning); comment text reaches the shell only via env (script injection);
  `persist-credentials: false` on checkout.
- **Build manually** — `workflow_dispatch` with `choice` inputs (platform, build type); branch via the built-in selector.
- **Distribute after merge** — `pull_request: closed` + merged + label `distribute` → release APK of the merge commit.
- Release APKs are signed with the debug key until a real upload key exists (installable for testers).
- **Flavors** (`mock` / `dev` / `prod`) come together with the backend; until then the choice is debug/release.

### Next (separate PRs)
- Quality gates: Detekt, ktlint (Spotless), SwiftLint, gitleaks (secret scanning — needed before Firebase).
- Firebase App Distribution upload in "Distribute after merge" (ADR on Firebase). Merged fork PRs get no secrets
  in `pull_request` workflows — switch to `pull_request_target` there (safe: it only builds code already on `main`).

### Server job (added 2026-12-21, ADR-032)
`Server — build & test` on `ubuntu-latest`: `check` of every server module (tests start PostgreSQL in Docker), the architecture
tests and the container image. `server/**` and `compose.yaml` run only this job; shared code runs all of them.

## Alternatives
- **Bitrise / Codemagic** — better mobile UX (signing, device farms), but another service and account;
  GitHub Actions is enough for build + test and keeps everything in the repo.
- **One macOS job for everything** — simpler, but slower and wastes macOS minutes on work Linux does faster.

## Consequences
- UI and screenshot tests exist on Android but run by hand (ADR-049); nothing runs on an emulator or a device yet.
- `setup-gradle@v6` caching is a closed-source component under Gradle's Terms of Use; acceptable for this project.
