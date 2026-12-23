package io.github.patrikstar.plaza.feature.auth.api

import kotlinx.coroutines.flow.Flow

/** How to address whoever is signed in. */
public interface SignedInUserSource {
    /** The full name, first name first; `null` while signed out. */
    public val name: Flow<String?>
}
