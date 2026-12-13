package io.github.patrikstar.plaza.core.navigation

/**
 * A [Route] presented modally — as a sheet over the screen below it — instead of being pushed (ADR-018).
 *
 * It is still an ordinary entry of the ONE back stack: `navigate` opens it, `back` closes it, and the screens below
 * stay where they are. Only the renderers look at this marker:
 * - Compose (`PlazaApp`): a scene strategy shows the entry in a Material 3 `ModalBottomSheet` over the previous entry;
 * - SwiftUI (`AppRouter`): a modal route on top of the stack is presented with `.sheet(item:)`, not pushed onto the
 *   `NavigationStack` path.
 *
 * The model allows a modal above another modal (it is just a list); the SwiftUI renderer supports one modal on top
 * for now.
 */
public interface ModalRoute : Route
