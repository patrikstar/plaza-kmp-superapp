package io.github.patrikstar.plaza.core.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The app's navigation state, shared by all three clients (ADR-008, lean first step in ADR-016).
 *
 * The back stack is plain data: ViewModels change it (`navigate`, `back`), the platform renders it
 * (Navigation 3 `NavDisplay` on Compose, `NavigationStack(path:)` on SwiftUI). One instance per app (Koin `single`).
 *
 * Scope of this version: ONE back stack. Tabs with their own stacks and a root stack for full-screen flows come
 * with the shell's second mini-app; the public operations below stay the same.
 *
 * Thread-safe: every change is an atomic `update` of a [StateFlow].
 *
 * @param startRoute the bottom of the stack; it can never be popped.
 */
public class Navigator(startRoute: Route) {

    private val mutableBackStack = MutableStateFlow(listOf(startRoute))

    /** Bottom first, current screen last. Never empty. */
    public val backStack: StateFlow<List<Route>> = mutableBackStack.asStateFlow()

    /** The screen on top. */
    public val current: Route get() = backStack.value.last()

    /**
     * Pushes [route]. A route equal to the current top is ignored: a double tap must not open the same screen
     * twice (and Navigation 3 needs unique entries on the stack).
     */
    public fun navigate(route: Route) {
        mutableBackStack.update { stack -> if (stack.last() == route) stack else stack + route }
    }

    /** Pops the top screen. Returns `false` at the root — the caller decides what "back" means there (exit app). */
    public fun back(): Boolean {
        var popped = false
        mutableBackStack.update { stack ->
            popped = stack.size > 1
            if (popped) stack.dropLast(1) else stack
        }
        return popped
    }

    /**
     * Replaces the whole stack, e.g. for a deep link or after logout. The first route becomes the new root.
     * An empty list is a programming error.
     */
    public fun replaceAll(stack: List<Route>) {
        require(stack.isNotEmpty()) { "Back stack can't be empty" }
        mutableBackStack.value = stack
    }

    /**
     * Accepts a stack the PLATFORM already changed — SwiftUI's swipe-back or system back button pops
     * `NavigationStack`'s path by itself, and the router reports the result here so shared state stays the source
     * of truth. Same as [replaceAll], except that an empty stack is ignored instead of failing: a platform must never
     * be able to crash the app by reporting a transient empty path.
     */
    public fun sync(stack: List<Route>) {
        if (stack.isEmpty()) return
        mutableBackStack.value = stack
    }
}
