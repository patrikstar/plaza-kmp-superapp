# CI workflows

Decisions: [ADR-014](adr/ADR-014-continuous-integration.md). All iOS builds are unsigned simulator builds.

| Workflow | Trigger | What it does |
|---|---|---|
| **Checks** (`checks.yml`) | every non-draft PR, push to `main` | tests + builds of the platforms the PR touches; gate `Checks passed` is required for merging |
| **Build on PR comment** (`build-on-pr-comment.yml`) | comment `/build …` on a PR | builds the PR head, replies with results and artifacts |
| **Build manually** (`build-manually.yml`) | Actions tab → Run workflow | builds any branch, chosen platform and build type |
| **Distribute after merge** (`distribute-after-merge.yml`) | PR with label `distribute` merged into `main` | release APK of the merged commit (→ Firebase App Distribution later) |
| **Update dependencies** (`update-dependencies.yml`) | Actions tab → Run workflow | Renovate opens update PRs (grouped minor/patch, separate majors) |
| Reusable: build Android / iOS | called by the above | the only place where apps are built and uploaded |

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

## Artifacts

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
