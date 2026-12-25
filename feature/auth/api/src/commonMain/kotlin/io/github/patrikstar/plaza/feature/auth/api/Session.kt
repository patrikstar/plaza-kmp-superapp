package io.github.patrikstar.plaza.feature.auth.api

/**
 * The signed-in user. Their tokens stay in the data layer: no screen needs them.
 *
 * @property isDemo nobody's account, only a look around (ADR-040).
 */
public data class Session(val userId: String, val name: String, val email: String, val isDemo: Boolean = false)
