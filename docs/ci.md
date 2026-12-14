# CI workflows

Decisions: [ADR-014](adr/ADR-014-continuous-integration.md), versioning: [ADR-015](adr/ADR-015-versioning-and-releases.md).
All iOS builds are unsigned simulator builds.

| Workflow | Trigger | What it does |
|---|---|---|
| **Checks** (`checks.yml`) | every non-draft PR, push to `main` | tests + builds of the platforms the PR touches; gate `Checks passed` is required for merging |
| **Build on PR comment** (`build-on-pr-comment.yml`) | comment `/build …` on a PR | builds the PR head, replies with results and artifacts |
| **Build manually** (`build-manually.yml`) | Actions tab → Run workflow | builds any branch, chosen platform and build type; takes a new build number |
| **Distribute after merge** (`distribute-after-merge.yml`) | PR with label `distribute` merged into `main` | release APK of the merged commit with a new build number (→ Firebase App Distribution later) |
| **Release** (`release.yml`) | push to `main` | release-please keeps the release PR up to date; merging it tags `v<version>` and creates a GitHub Release |
| **Update dependencies** (`update-dependencies.yml`) | Actions tab → Run workflow | Renovate opens update PRs (grouped minor/patch, separate majors) |
| Reusable: build Android / iOS | called by the above | the only place where apps are built and uploaded |
| Reusable: next build number | Build manually, Distribute after merge | `BUILD_NUMBER` + 1, tag `build/<n>` |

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
| Version | `versionName` | `MARKETING_VERSION` (`CFBundleShortVersionString`) | `plaza.version` in `gradle.properties` + `iosApp/Plaza/Version.xcconfig`, both bumped by release-please |
| Build number | `versionCode` | `CURRENT_PROJECT_VERSION` (`CFBundleVersion`) | repo variable `BUILD_NUMBER` |

Which build gets which build number:

| Build | Build number |
|---|---|
| Local (Android Studio, Xcode), Checks | `1` |
| `/build` on a PR | current `BUILD_NUMBER` (not incremented) |
| Build manually, Distribute after merge | `BUILD_NUMBER + 1`, commit tagged `build/<n>` |

- Which commit is build 42? `git fetch --tags && git show build/42`.
- Local build with a specific number: `./gradlew :app:android:assembleDebug -Pplaza.buildNumber=42`,
  `PLAZA_BUILD_NUMBER=42 scripts/ci/build-ios-app.sh PlazaSwiftUI Debug`.
- Don't edit `plaza.version` / `Version.xcconfig` by hand — release-please owns it. To force a version, put `Release-As: 1.0.0` in the
  body of a commit on `main`.
- Never lower `BUILD_NUMBER` (Settings → Secrets and variables → Actions → Variables): installers refuse
  lower build numbers, and the next build would fail on an existing `build/<n>` tag.

## Releases (release-please)

1. Merge PRs with Conventional Commit titles (`feat(split): …`, `fix: …`) as usual.
2. The **Release** workflow keeps one PR `chore(main): release <version>` open with the bumped version and
   `CHANGELOG.md`. Before 1.0: `feat` → `0.x+1.0`, `fix` → `0.x.y+1`. Only `feat`, `fix` and `deps` start a release;
   `ci`/`docs`/`chore`/`perf`/… alone don't (they ride along with the next one).
3. Merge the release PR when you want a release → tag `v<version>` + GitHub Release.
   To distribute that version, add the label `distribute` to the release PR before merging.

One-time bootstrap (already-released starting point, so release-please doesn't scan the whole history):
`gh release create v0.1.0 --target main --title v0.1.0 --notes "Initial version: versioning and releases set up."`
— run once, right after the PR introducing release-please is merged.

## Bot token (`PLAZA_BOT_TOKEN`)

Needed by Release, Build manually and Distribute after merge (they fail early with a message if it's missing).
`GITHUB_TOKEN` can't write repository variables, and PRs it opens don't trigger Checks.

1. GitHub → Settings → Developer settings → Personal access tokens → **Fine-grained tokens** → Generate new token.
2. Resource owner: you; Repository access: **Only select repositories** → `plaza-kmp-superapp`.
3. Repository permissions, all **Read and write**: Contents, Pull requests, Issues, Variables
   (Metadata: read is added automatically). Expiration: e.g. 90 days (set a reminder to rotate it).
4. Repo → Settings → Secrets and variables → Actions → New repository secret → `PLAZA_BOT_TOKEN`.

The variable `BUILD_NUMBER` doesn't need to be created: the first numbered build creates it with value `1`.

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

## Working with PRs efficiently

- Open PRs as **draft** (`gh pr create --draft --fill`) and push freely — no CI runs.
  `gh pr ready` (or "Ready for review") starts Checks.
- **iOS checks on PRs are opt-in**: add the label `ios-checks` (`gh pr edit <n> --add-label ios-checks`) to run
  `iOS — build & test` on a PR; with the label it blocks merging like any other check. Without it only Android runs;
  `main` always runs iOS too, so an iOS break shows up right after merge at the latest. A quick look without
  blocking: `/build ios`.
- Checks skip platforms a PR doesn't touch (see `scripts/ci/detect-changes.sh`); try it locally:
  `git diff --name-only origin/main | scripts/ci/detect-changes.sh`.
- Need a build of a draft? Comment `/build …` — it works on drafts too.

## Caches

`setup-kmp` restores the Gradle cache and, for iOS jobs, `~/.konan`. Both are **saved only when `write-cache` is
true** (pushes to `main`); PR and PR-comment builds restore read-only, so untrusted code cannot poison the cache.
