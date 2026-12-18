# ADR-007: Dependency injection

- **Status:** Accepted
- **Date:** 2026-12-09

## Context
DI must work in shared KMP code (Android, iOS), be callable from Swift, scale to a super app, and ideally be reusable on the Ktor server. Candidates (Dec 2026): **Koin 4.2.x** (LTS line for Kotlin 2.x, company-backed by Kotzilla, now with a K2 compiler plugin for compile-time validation) and **Metro 1.x** (compile-time, Dagger/Anvil-style, aggregation via `@ContributesIntoSet`).

## Decision
**Koin 4.2.x + Koin Compiler Plugin** (compile-time validation, no KSP).
- Each feature exposes Koin modules from its implementation modules (e.g. `splitDataModule`, `splitPresentationModule`); `api` modules contain no DI code.
- **Assemblers** (`app/android`, `umbrella/*`, `server/app`) list the modules explicitly — consistent with ADR-004 (only assemblers know implementations).
- **Mini-app registry:** each mini-app binds its entry as `MiniApp` (`single { SplitMiniApp() } bind MiniApp::class`); the shell resolves `getAll<MiniApp>()`. Adding a mini-app = add its module to the assembler list (one line).
- **Swift access:** `umbrella/shared` (iosMain) exposes a small Kotlin entry point (`initKoin()` + typed factory functions for ViewModels). Swift never touches Koin APIs directly.
- **Server:** Koin for Ktor as well — one DI approach across the repo.

## Alternatives
- **Metro** — rejected for now: steeper learning curve, mostly single-maintainer, another compiler plugin. Its strongest advantage (automatic aggregation) is replaced by an explicit one-line module list.

## Consequences
- Kotlin upgrades are gated by both SKIE and the Koin Compiler Plugin supporting the new version (both compiler plugins).
- Explicit module lists in assemblers — slightly more manual, but very readable.

## Amendment 1 (2026-12-11): findings from the first wiring (Koin 4.2.2, Compiler Plugin 1.2.3)
- **Entry points must declare a definition of their own.** With plugin 1.2.x the full-graph check for `startKoin`
  runs only in a module that declares at least one DSL definition itself; otherwise it is silently skipped
  (warning `KOIN-W013`). Each assembler therefore owns a real module: `AppInfo` (version, debug flag, platform),
  which only the assembler can know. Verified by a negative test: removing `splitDataModule` from `startKoin`
  fails `:app:android:compileKotlin`. Revisit when a plugin release checks from any entry point.
- **Internal constructors work**: definitions live in the same Gradle module as the class
  (`viewModel<GroupsViewModel>()` in `feature:split:presentation`), so implementations stay `internal`.
- **Function-built objects** use `create(::function)` (e.g. `MoneyFormatter`); classic `single { … }` lambdas are
  invisible to compile-time validation. Imports must come from `org.koin.plugin.module.dsl`.
- **Swift naming:** Kotlin `initKoin()` is exported as `doInitKoin()` (Objective-C reserves the `init` prefix).

## Amendment 2 (2026-12-18): one shared graph, `app:graph`
The three assemblers each created `Navigator(startRoute = SplitRoute.Groups)` and listed every Koin module, so a new
feature had to be added in three places (and the deferred SwiftUI list could drift unnoticed, failing at runtime).
- **`app:graph`** (pure Kotlin KMP, used by `app/android` and both umbrellas) exposes `plazaModule`: it
  `includes(...)` the core and feature modules and defines the app-wide `Navigator` with the start route
  (`create(::appNavigator)`, visible to the plugin).
- **Assemblers** start Koin with their own module (`AppInfo`, which also satisfies `KOIN-W013`) plus `plazaModule`.
  iOS `AppInfo` is read by `iosAppInfo(platform)` in `core:common` (iosMain).
- **Validation is unchanged:** the Compiler Plugin follows `includes`. Verified by a negative test: dropping
  `corePresentationModule` from the graph fails `:app:android:compileKotlin` with `KOIN-D001`.
- The start route moves to the shell when it becomes the tab host (M3).
