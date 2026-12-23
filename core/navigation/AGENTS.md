# core/navigation

Shared `Navigator` with one back stack (ADR-016; target design ADR-008), exported to Swift.
- `Route` marker; `ModalRoute : Route` = shown as a sheet (ADR-018). Payloads are ids, not objects.
- `MiniApp` (id, entry route, order): what the main screen lists (ADR-022, ADR-041). Mini-apps bind it in Koin.
- `MiniAppBadge` (id, count): the number on its icon, for a mini-app that has one (Chat's unread, ADR-031).
- `navigate` ignores a route equal to the top; `sync` is for stack changes made by the platform (swipe-back);
  the stack is never empty.
- Pure Kotlin, no androidx/Navigation 3 types here. Unit-test every operation (`NavigatorTest`).
