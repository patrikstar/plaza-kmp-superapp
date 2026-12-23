package io.github.patrikstar.plaza.core.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The app's back stack, shared by all clients (ADR-008, ADR-016): ViewModels change it, the platform renders it.
 * One stack: a tab (ADR-045) lies right above the start screen, and what it opens above the tab.
 *
 * @param startRoute can never be popped.
 */
public class Navigator(startRoute: Route) {

    private val mutableBackStack = MutableStateFlow(listOf(startRoute))

    /** Bottom first. Never empty. */
    public val backStack: StateFlow<List<Route>> = mutableBackStack.asStateFlow()

    public val current: Route get() = backStack.value.last()

    /** Pushes [route], or pops back to it if it's already on the stack: Navigation 3 and SwiftUI need unique entries. */
    public fun navigate(route: Route) {
        mutableBackStack.update { stack ->
            val existingIndex = stack.indexOf(route)
            if (existingIndex == -1) stack + route else stack.subList(0, existingIndex + 1).toList()
        }
    }

    /**
     * Shows the tab [route] and closes everything that was open. It opens over the first screen of the stack, so Back
     * from any other tab leads there, and that screen keeps its state.
     */
    public fun selectTab(route: Route) {
        mutableBackStack.update { stack -> listOf(stack.first(), route).distinct() }
    }

    /** For screens that lead to each other, so that Back from either returns to where the first one was opened. */
    public fun replaceCurrent(route: Route) {
        mutableBackStack.update { stack -> stack.dropLast(1) - route + route }
    }

    /** `false` at the root: the caller decides what Back means there. */
    public fun back(): Boolean {
        var popped = false
        mutableBackStack.update { stack ->
            popped = stack.size > 1
            if (popped) stack.dropLast(1) else stack
        }
        return popped
    }

    /** For a deep link or after logout. */
    public fun replaceAll(stack: List<Route>) {
        require(stack.isNotEmpty()) { "Back stack can't be empty" }
        mutableBackStack.value = stack
    }

    /**
     * Takes a stack the platform already changed (SwiftUI swipe-back). Unlike [replaceAll], an empty stack is
     * ignored: a transient empty path from the platform must not crash the app.
     */
    public fun sync(stack: List<Route>) {
        if (stack.isEmpty()) return
        mutableBackStack.value = stack
    }
}
