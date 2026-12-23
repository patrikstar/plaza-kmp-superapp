# core/navigation

Shared `Navigator` with one back stack (ADR-016; target design ADR-008), exported to Swift.
- `Route` marker; `ModalRoute : Route` = shown as a sheet (ADR-018). Payloads are ids, not objects.
- `MiniApp` (id, entry route, order): what the main screen lists (ADR-022, ADR-041). Mini-apps bind it in Koin.
- `AppTab` (id, route, order, count): a tab of the bar at the bottom (ADR-045), bound in Koin by its feature. `selectTab` puts it
  over the first screen of the stack; never `navigate` to a tab.
- `navigate` ignores a route equal to the top; `sync` is for stack changes made by the platform (swipe-back);
  the stack is never empty.
- Pure Kotlin, no androidx/Navigation 3 types here. Unit-test every operation (`NavigatorTest`).
