# ADR-015: Versioning and releases

- **Status:** Accepted
- **Date:** 2026-12-13

## Context
Every app build carries two numbers:
- **version** — human-readable, semantic (Android `versionName`, iOS `MARKETING_VERSION` → `CFBundleShortVersionString`);
- **build number** — a monotonically increasing integer that stores and installers compare
  (Android `versionCode`, iOS `CURRENT_PROJECT_VERSION` → `CFBundleVersion`).

Until now both were hard-coded (`0.1.0`/`1` on Android, `1.0`/`1` on iOS). Distributed builds (Firebase App
Distribution soon, ADR-014) need a unique, increasing build number, and Android, iOS-Compose and iOS-SwiftUI must
show the same version (ADR-011). Commits on `main` already follow Conventional Commits (squash merge = PR title).

## Decision
### Build number = repository variable `BUILD_NUMBER`, incremented by CI
- Only **distributable** builds take a new number: "Distribute after merge" and "Build manually".
  Both call the reusable workflow `reusable-next-build-number.yml`, which:
  1. reads `BUILD_NUMBER` through the REST API (the `vars` context is a snapshot from the start of the run);
  2. creates the lightweight tag **`build/<n+1>`** on the built commit — traceability (which commit is build 42?)
     and a guard: creating an existing tag fails, so a number is never handed out twice;
  3. writes `n+1` back.
  The job runs under `concurrency: { group: build-number, queue: max }`: one taker at a time across the repo, up to
  100 waiting runs keep their place (the default queue would cancel all but the newest pending run).
- `/build` on a PR reads the current value without incrementing (PR builds aren't distributed).
- **Checks and local builds don't pass a number** → `1`. Checks publish nothing, and a changing `versionCode` in
  `BuildConfig`/manifest would invalidate the Gradle build cache after every distribution.
- Android: `-Pplaza.buildNumber=<n>` (Gradle property, default `1`, must be a positive integer).
  iOS: `CURRENT_PROJECT_VERSION=<n>` on the `xcodebuild` command line (`scripts/ci/build-ios-app.sh`, env
  `PLAZA_BUILD_NUMBER`). Android and iOS of one "Build manually" run share the number.
- Artifacts of distributable builds are named after the number: `plaza-android-release-b42`.

### Version = `plaza.version` in `gradle.properties`, managed by release-please
- `gradle.properties`: `plaza.version=0.1.0` between `# x-release-please-start-version` / `# x-release-please-end`.
  Android reads it as `versionName`.
- iOS: `iosApp/Plaza/Version.xcconfig` (`MARKETING_VERSION = 0.1.0 // x-release-please-version`,
  `CURRENT_PROJECT_VERSION = 1`) is the **base configuration of the project** for Debug and Release; both targets
  inherit it (no target-level overrides). So a local Xcode build shows the same version as Android.
  CI additionally passes `MARKETING_VERSION` (read from `gradle.properties`) and `CURRENT_PROJECT_VERSION` to
  `xcodebuild` — command-line settings win over xcconfig, so CI can't drift even if the two files disagree.
- Workflow **Release** (`release.yml`, push to `main`) runs `googleapis/release-please-action@v5`
  (release-type `simple`, `release-please-config.json` + `.release-please-manifest.json`). It keeps one release
  PR open that bumps the version, `CHANGELOG.md`, the manifest, `gradle.properties` and `Version.xcconfig`
  (`extra-files`, generic updater). Merging it tags `v<version>` and creates a GitHub Release with the changelog.
- Bumping before 1.0 (`bump-minor-pre-major`): `feat` and breaking changes → minor (`0.2.0`), `fix` → patch.
  Only `feat`, `fix` and `deps` are "releasable units"; other types never open a release PR on their own.
  `1.0.0` is a deliberate decision (`Release-As: 1.0.0` in a commit body), never automatic.
- Changelog shows Features, Bug fixes, Performance, Reverts; `ci`, `docs`, `chore`, `refactor`, `build`, `test` are hidden.
- Bootstrap: a GitHub Release `v0.1.0` on the `main` commit that introduces this setup, so release-please only
  looks at commits after it.

### Bot token
One **fine-grained PAT** limited to this repository → secret **`PLAZA_BOT_TOKEN`**, permissions Contents,
Pull requests, Issues, Variables: read & write. `GITHUB_TOKEN` can't write repository variables, and PRs it creates
don't trigger workflows (the release PR would never get `Checks passed`). Every workflow that needs it checks for it
first and fails with a pointer to `docs/ci.md`.

## Alternatives
- **Build number from `github.run_number`** — free and monotonic, but per workflow: two workflows produce
  colliding numbers, and renaming/recreating a workflow resets it.
- **Build number from commit count** (`git rev-list --count HEAD`) — reproducible, but needs full clones, isn't
  unique across branches (manual builds of feature branches), and squash/rebase can make it go down.
- **Timestamp** — no state, but `yyMMddHHmm` (2612131224) already exceeds Android's `versionCode` limit
  (2 100 000 000), shorter formats can collide, and it isn't readable as "the 42nd build".
- **Version in a separate `version.txt` / Gradle plugin (axion, reckon)** — git-tag-derived versions are elegant but
  don't produce a changelog or a reviewable release PR; release-please keeps releases explicit.
- **semantic-release** — releases on every merge, Node-centric; the release PR gives a moment to decide.

## Consequences
- "Build manually" and "Distribute after merge" don't work until `PLAZA_BOT_TOKEN` exists (they fail with a clear message).
- PRs from forks get no secrets in `pull_request` runs → "Distribute after merge" can't number them (see ADR-014, Next).
- The PAT expires: rotate it (calendar reminder); a missing/expired token fails the first step of each workflow.
- Tags `build/*` accumulate — cheap; they are the history of distributed builds.
- PR titles must be Conventional Commits, otherwise the change is invisible to release-please
  (a PR-title check can come with the quality gates).
