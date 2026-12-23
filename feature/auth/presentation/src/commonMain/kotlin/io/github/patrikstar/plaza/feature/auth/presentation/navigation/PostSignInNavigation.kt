package io.github.patrikstar.plaza.feature.auth.presentation.navigation

/**
 * Leaves the sign-in flow once a session has started. Auth is a platform feature and knows no other feature
 * (ADR-004, ADR-021): the app graph implements this and decides what opens.
 */
public fun interface PostSignInNavigation {
    /**
     * Replaces the whole back stack, so Back never returns to sign-in.
     *
     * @param isNewAccount the person has just signed up.
     */
    public fun open(isNewAccount: Boolean)
}
