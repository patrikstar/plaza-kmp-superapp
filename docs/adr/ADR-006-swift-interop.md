# ADR-006: Kotlin ↔ Swift interop

- **Status:** Accepted
- **Date:** 2026-12-09

## Context
The SwiftUI target consumes shared presentation code (ADR-005): `StateFlow` state, `Flow` effects, sealed intents/effects, suspend calls. The default Objective-C export loses generics on protocols, turns sealed hierarchies into plain class trees, and exposes suspend functions without proper cancellation.

Options (status as of Dec 2026):
- **Objective-C export only** — what every production KMP iOS app is built on; least convenient.
- **SKIE (Touchlab)** — third-party compiler plugin on top of Obj-C export: sealed → exhaustive Swift enums (`onEnum(of:)`), Flow → `AsyncSequence`, suspend → `async` with cancellation, default args. Not official; lags new Kotlin releases (e.g. 0.10.15 added Kotlin 2.4.20 support ~3 weeks after the Kotlin release, contributed by the community).
- **KMP-NativeCoroutines** — narrower (suspend/Flow only), conservative; the default in JetBrains' official tutorial.
- **Swift Export (JetBrains)** — official future path; Flow → AsyncSequence, sealed classes, cross-language inheritance; early stage; no public production case studies found.

No reliable public data shows which tool large apps use on top of Obj-C export; SKIE and KMP-NativeCoroutines are both mainstream.

## Decision
- **`umbrella/shared` (SwiftUI target): Obj-C export + SKIE** — chosen for Swift ergonomics.
- **`umbrella/sharedCompose` (Compose target): plain Obj-C export, no SKIE** — Swift only calls `MainViewController()`.
- **Kotlin version is pinned to what SKIE supports** (currently 2.4.20); upgrade Kotlin only after SKIE supports the target version.

### Migration safety rules
- Swift screens never talk to Kotlin directly — only through a thin layer of Swift ViewModel wrappers. Migration (to KMP-NativeCoroutines or Swift Export) changes wrappers, not screens.
- Use only features all candidates can express: sealed types, Flow, suspend. No SKIE-only tricks in the public API.
- Errors are modelled as data in `UiState`, not as exceptions thrown from Flows.

### Follow-up
- Spike branch after the first working screen: build the same framework with Swift Export, compare the generated Swift API, document findings.
- Re-evaluate when Swift Export is Stable or if SKIE falls behind Kotlin releases.

## Consequences
- Best Swift ergonomics now, at the cost of a third-party dependency and possible Kotlin upgrade delays.
- Exit path is cheap by design.
