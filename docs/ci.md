# CI workflows

Decisions: [ADR-014](adr/ADR-014-continuous-integration.md), versioning: [ADR-015](adr/ADR-015-versioning.md).
All iOS builds are unsigned simulator builds.

| Workflow | Trigger | What it does |
|---|---|---|
| **Checks** (`checks.yml`) | every non-draft PR, push to `main` | tests + builds of the platforms the PR touches; gate `Checks passed` is required for merging |
| **Build on PR comment** (`build-on-pr-comment.yml`) | comment `/build …` on a PR | builds the PR head, replies with results and artifacts |
| **Build manually** (`build-manually.yml`) | Actions tab → Run workflow | builds any branch, chosen platform and build type; takes a new build number |
| **Distribute after merge** (`distribute-after-merge.yml`) | PR with label `distribute` merged into `main` | release APK of the merged commit with a new build number (→ Firebase App Distribution later) |
| **Update dependencies** (`update-dependencies.yml`) | Actions tab → Run workflow | Renovate opens update PRs (grouped minor/patch, separate majors) |
| Reusable: build Android / iOS | called by the above | the only place where apps are built and uploaded |
| Reusable: next build number | Build manually, Distribute after merge | `BUILD_NUMBER_DEV` + 1, tag `build/dev/<n>` |

## Build on PR comment

```
/build                      # all, debug
/build android release
/build ios                  # both iOS apps
/build ios-compose
/build ios-swiftui release
```

Only the repo owner, members and collaborators can trigger it. The bot reacts 👀 and replies with a table of results
and a link to the artifacts. Works only once the workflow file is on `main` (`issue_comment` always runs `main`'s version).

## Build manually

Actions → **Build manually** → **Run workflow** → pick the branch ("Use workflow from"), platform, build type.
Terminal: `gh workflow run build-manually.yml -r <branch> -f platform=android -f build-type=release`.

## Distribute after merge

Add the label `distribute` to a PR before merging (`gh pr edit <n> --add-label distribute`).

## Versioning

| | Android | iOS | Source |
|---|---|---|---|
| Version | `versionName` | `MARKETING_VERSION` (`CFBundleShortVersionString`) | by hand: `plaza.version` in `gradle.properties` **and** `MARKETING_VERSION` in `iosApp/Plaza/Version.xcconfig` |
| Build number | `versionCode` | `CURRENT_PROJECT_VERSION` (`CFBundleVersion`) | repo variables `BUILD_NUMBER_DEV` / `BUILD_NUMBER_PROD`, reserved by CI |

Which build gets which build number:

| Build | Build number |
|---|---|
| Local (Android Studio, Xcode) | `1` |
| Checks | `1` (passed explicitly) |
| `/build` on a PR | current `BUILD_NUMBER_DEV`, not incremented |
| Build manually, Distribute after merge | reserved: `BUILD_NUMBER_DEV + 1`, commit tagged `build/dev/<n>` |
| Store builds (later, prod flavor) | reserved from `BUILD_NUMBER_PROD`, tagged `build/prod/<n>` |

Separate dev and prod counters keep prod numbers consecutive (12, 13, 14 — not 12, 57, 90).

- A CI build without a number fails on purpose (Gradle and `build-ios-app.sh` check `CI`).
- **Bump the version:** change both `plaza.version` and `MARKETING_VERSION` in one PR — the iOS build fails if they
  differ.
- Which commit is dev build 42? `git fetch --tags && git show build/dev/42`.
- Local build with a specific number: `./gradlew :app:android:assembleDebug -Pplaza.buildNumber=42`,
  `PLAZA_BUILD_NUMBER=42 scripts/ci/build-ios-app.sh PlazaSwiftUI Debug`.
- Never lower `BUILD_NUMBER_DEV` / `BUILD_NUMBER_PROD` (Settings → Secrets and variables → Actions → Variables):
  the next reservation refuses to go below the highest `build/<counter>/<n>` tag. The variables don't need to be
  created — the first reservation does it.

## Build number token (`BUILD_NUMBER_TOKEN`)

Needed by Build manually and Distribute after merge (they fail early with a message if it's missing).
`GITHUB_TOKEN` can't write repository variables.

1. GitHub → your Settings → Developer settings → Personal access tokens → **Fine-grained tokens** → Generate new token.
2. Repository access: **Only select repositories** → `plaza-kmp-superapp`.
3. Repository permissions: **Variables → Read and write**. Nothing else (Metadata: read is added automatically).
   Expiration: e.g. 90 days — set a reminder to rotate it.
4. Repo → Settings → Secrets and variables → Actions → **Secrets** → New repository secret → `BUILD_NUMBER_TOKEN`.
   (Repository secret, not an Environment secret — our jobs don't use environments.)

## Artifacts

- Distributable builds are named after the build number (`…-b42`), PR builds after the PR (`…-pr17`).
- Android: `plaza-android-<type>-…` → `app-<type>.apk` (`adb install app-debug.apk`). Release APKs are signed with
  the debug key until a real upload key exists.
- iOS: `plaza-ios-<type>-…-<Scheme>` → `<Scheme>.app.zip` → unzip → `xcrun simctl install booted <Scheme>.app`
  (simulator only).
- Kept for 14 days.

## Update dependencies (Renovate, manual)

No bot runs on a schedule: Actions → **Update dependencies** → **Run workflow**. Renovate (config:
`.github/renovate.json5`) opens one PR with all minor/patch updates and one PR per major update, for GitHub Actions,
the Gradle version catalog and the Gradle wrapper. **Kotlin, SKIE and the Koin Compiler Plugin are excluded** —
they are upgraded together by hand (ADR-006, ADR-007).

One-time setup — secret `RENOVATE_TOKEN`:
1. GitHub → Settings → Developer settings → Personal access tokens → **Tokens (classic)** → Generate new token.
2. Scopes: `public_repo` and `workflow`. Expiration: e.g. 90 days (set a reminder to rotate it).
3. Repo → Settings → Secrets and variables → Actions → New repository secret → `RENOVATE_TOKEN`.

Why not `GITHUB_TOKEN`: PRs it creates don't trigger workflows (no Checks → can't merge), and it can't change
workflow files.

## Token rotation

| Token | Kind | Expires | Used by |
|---|---|---|---|
| `BUILD_NUMBER_TOKEN` | fine-grained PAT | ≈ 2027-03-04 (rotated 2026-12-18) | Build manually, Distribute after merge |
| `RENOVATE_TOKEN` | classic PAT | _set on rotation_ | Update dependencies |

To rotate (same for both tokens):
1. GitHub → Settings → Developer settings → Personal access tokens → open the token → **Regenerate token**
   (keeps repository access and permissions), pick the expiration (90 days).
2. Repo → Settings → Secrets and variables → Actions → **Secrets** → the secret → **Update** → paste the new value.
3. Check it: Actions → **Build manually** → Run workflow (for `RENOVATE_TOKEN`: **Update dependencies**). The
   job reserves the next build number, so `BUILD_NUMBER_DEV` goes up by one; that is expected.
4. Write the new expiry date in the table above (a `docs:` commit) and set a calendar reminder a week before it.

## Working with PRs efficiently

- Open PRs as **draft** (`gh pr create --draft --fill`) and push freely — no CI runs.
  `gh pr ready` (or "Ready for review") starts Checks.
- **iOS checks on PRs are opt-in**: add the label `ios-checks` (`gh pr edit <n> --add-label ios-checks`) to run
  `iOS — build & test` on a PR; with the label it blocks merging like any other check. Without it only Android runs;
  `main` always runs iOS too, so an iOS break shows up right after merge at the latest. A quick look without
  blocking: `/build ios`.
- The server has its own job, `Server — build & test`; a PR that touches only `server/` runs nothing else.
- Checks skip platforms a PR doesn't touch (see `scripts/ci/detect-changes.sh`); try it locally:
  `git diff --name-only origin/main | scripts/ci/detect-changes.sh`.
- Need a build of a draft? Comment `/build …` — it works on drafts too.

## Caches

`setup-kmp` restores the Gradle cache and, for iOS jobs, `~/.konan`. Both are **saved only when `write-cache` is
true** (pushes to `main`); PR and PR-comment builds restore read-only, so untrusted code cannot poison the cache.
