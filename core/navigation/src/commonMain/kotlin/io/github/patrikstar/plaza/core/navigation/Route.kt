package io.github.patrikstar.plaza.core.navigation

/**
 * Marker for every destination in the app (ADR-016).
 *
 * Our own type instead of Navigation 3 `NavKey`: presentation modules and the Swift header stay free of androidx
 * navigation types. Compose `NavDisplay` accepts any `List<T : Any>`, so nothing is lost there.
 *
 * Rules for implementations:
 * - `data class` / `data object` — equality is how the back stack, `NavDisplay` and SwiftUI `NavigationStack`
 *   tell destinations apart;
 * - simple payloads only (ids, not objects): a route must stay cheap to compare and, later, to serialize.
 */
public interface Route
