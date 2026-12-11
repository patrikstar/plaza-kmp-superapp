# CI workflows

Decisions: [ADR-014](adr/ADR-014-continuous-integration.md). All iOS builds are unsigned simulator builds.

| Workflow | Trigger | What it does |
|---|---|---|
| **Checks** (`checks.yml`) | every PR, push to `main` | tests + builds of all three clients; required for merging |
| **Build on PR comment** (`build-on-pr-comment.yml`) | comment `/build …` on a PR | builds the PR head, replies with results and artifacts |
| **Build manually** (`build-manually.yml`) | Actions tab → Run workflow | builds any branch, chosen platform and build type |
| **Distribute after merge** (`distribute-after-merge.yml`) | PR with label `distribute` merged into `main` | release APK of the merged commit (→ Firebase App Distribution later) |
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
