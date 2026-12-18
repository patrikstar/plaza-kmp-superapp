package io.github.patrikstar.plaza.core.navigation

/**
 * A [Route] shown as a sheet over the screen below it (ADR-018). Still an ordinary back stack entry; only the
 * renderers look at this marker. The SwiftUI renderer supports one modal on top for now.
 */
public interface ModalRoute : Route
