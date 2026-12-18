package io.github.patrikstar.plaza.core.navigation

/**
 * A destination (ADR-016). Our own type, not Navigation 3 `NavKey`, so the Swift header stays free of androidx.
 * Implement as `data class` / `data object` with ids only: the back stack tells routes apart by equality.
 */
public interface Route
