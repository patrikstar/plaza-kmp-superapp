# core/navigation

Shared `Navigator` with one back stack (ADR-016; target design ADR-008), exported to Swift.
- `Route` marker; `ModalRoute : Route` = shown as a sheet (ADR-018). Payloads are ids, not objects.
- `navigate` ignores a route equal to the top; `sync` is for stack changes made by the platform (swipe-back);
  the stack is never empty.
- Pure Kotlin, no androidx/Navigation 3 types here. Unit-test every operation (`NavigatorTest`).
