# ADR-015: Versioning

- **Status:** Accepted
- **Date:** 2026-12-14

## Context
Every app build carries two numbers:
- **version** — human-readable (Android `versionName`, iOS `MARKETING_VERSION` → `CFBundleShortVersionString`);
- **build number** — an increasing integer that stores and installers compare
  (Android `versionCode`, iOS `CURRENT_PROJECT_VERSION` → `CFBundleVersion`).

Both were hard-coded and differed between platforms (`0.1.0`/`1` on Android, `1.0`/`1` on iOS). Distributed builds
(Firebase App Distribution soon, ADR-014) need a unique, increasing build number, and Android, iOS-Compose and
iOS-SwiftUI must show the same version (ADR-011). Flavors (`dev`/`prod`) and build types (`debug`/`release`)
come later and must fit in without a redesign.

## Decision
### Build number = repository variables `BUILD_NUMBER_DEV` / `BUILD_NUMBER_PROD`, reserved by CI
- **One counter per environment** (decided 2026-12-14): `dev` and `prod` are separate apps (different
  applicationId / bundle id suffix once flavors exist), so each has its own sequence. With a shared counter, prod
  numbers would jump by every dev build in between (prod 12 → 57), which looks odd to store users and testers.
  Within one environment, both platforms and both build types share the counter.
- Until flavors exist every CI build is a **dev** build (debug-signed, for testers); `prod` is used by store
  builds later.
- Only builds that **leave CI as something installable** reserve a number: "Distribute after merge" and
  "Build manually". Both call `reusable-next-build-number.yml`, which:
  1. reads `BUILD_NUMBER_<COUNTER>` through the REST API (the `vars` context is a snapshot from the start of the run);
  2. guards: numeric, **not below the highest `build/<counter>/<n>` tag** (catches a deleted or hand-edited variable),
     not above Google Play's limit 2 100 000 000;
  3. creates the lightweight tag **`build/<counter>/<n+1>`** on the built commit — traceability ("which commit is
     dev build 42?")
     and an **atomic lock**: GitHub refuses to create an existing ref, so a number can't be handed out twice;
  4. writes `n+1` back.
  The job runs under `concurrency: { group: build-number-<counter>, queue: max }` (one at a time per counter, up to 100
  waiting runs keep their turn) and is never cancelled mid-way.
- `/build` on a PR and Checks don't reserve: `/build` uses the current value (artifacts only), Checks pass `1`.
  When `/build` starts uploading to Firebase, it reserves like the others.
- **A CI build without a number fails by design** (`CI=true` and no number → error), so nothing can leave CI with
  a number that wasn't handed out. Local builds (Android Studio, Xcode) get `1`.
- Android: `-Pplaza.buildNumber=<n>`, applied lazily per variant (`androidComponents.onVariants` →
  `output.versionCode`), so Gradle runs under Xcode (iOS framework, also `CI=true`) don't need it.
  iOS: `CURRENT_PROJECT_VERSION=<n>` on the `xcodebuild` command line (`scripts/ci/build-ios-app.sh`,
  env `PLAZA_BUILD_NUMBER`). Android and iOS of one "Build manually" run share the number.
- Artifacts of numbered builds are named after it: `plaza-android-release-b42`.
- **Precondition for prod builds:** dev and prod must have different application / bundle ids, otherwise a dev
  build could be installed over prod with an unrelated number.

### Version = edited by hand, in two files
- `gradle.properties`: `plaza.version=0.1.0` → Android `versionName`.
- `iosApp/Plaza/Version.xcconfig`: `MARKETING_VERSION = 0.1.0`, `CURRENT_PROJECT_VERSION = 1`. It is the **base
  configuration of the Plaza project** (Debug and Release); both targets inherit it, no target-level overrides.
  A local Xcode build shows the same version as Android.
- A version bump is an ordinary PR changing both lines. `build-ios-app.sh` fails if they differ, so Checks catch
  a half-done bump. CI also passes `MARKETING_VERSION` from `gradle.properties` to `xcodebuild` explicitly.
- Later, flavors add a suffix, not a second version: `0.2.0-dev` (`versionNameSuffix`, xcconfig per flavor).

### Token
`BUILD_NUMBER_TOKEN` — fine-grained PAT, this repository only, **Variables: read & write and nothing else**
(`GITHUB_TOKEN` can't write repository variables). Tags are created with `GITHUB_TOKEN` (`contents: write` on the
calling job only). The reserving workflows check for the secret first and fail with a pointer to `docs/ci.md`.

## Alternatives
- **release-please** (version bumped from Conventional Commits by a release PR, CHANGELOG, GitHub Releases) —
  implemented first, then dropped: an extra PR and a second, broader token for little gain while releases are
  rare and decided by hand. Can be added later without touching the build number.
- **Version in a repository variable** — no file changes, but local builds wouldn't know it and changes aren't
  reviewed or visible in git history.
- **Version from git tags** (`git describe`) — no file edits, but CI needs full clones with tags and Xcode needs a
  script instead of an xcconfig.
- **Build number from `github.run_number`** — per workflow: two workflows collide; recreating a workflow resets it.
- **Build number from commit count** — needs full clones, isn't unique across branches (manual builds of feature
  branches), can go down after history rewrites.
- **Timestamp** — `yyMMddHHmm` (2612131224) already exceeds Play's limit; shorter formats can collide.
- **One counter for everything** — simplest and still valid for stores (numbers only must increase per app), but
  prod numbers would jump by all dev builds in between.
- **Claim check instead of a tag lock** (write `n|run`, wait, read back) — not atomic: a run that read `n` before
  another run's write can still read its own claim back; only `concurrency` prevents duplicates. The tag is atomic.

## Consequences
- "Build manually" and "Distribute after merge" don't work until `BUILD_NUMBER_TOKEN` exists (clear error).
- PRs from forks get no secrets in `pull_request` runs → "Distribute after merge" can't number them (ADR-014, Next).
- The PAT expires: rotate it (calendar reminder).
- Tags `build/dev/*`, `build/prod/*` accumulate — cheap; they are the history of distributed builds.
