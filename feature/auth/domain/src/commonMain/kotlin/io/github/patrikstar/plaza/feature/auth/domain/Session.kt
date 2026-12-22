package io.github.patrikstar.plaza.feature.auth.domain

/** The signed-in user. Their tokens stay in the data layer: no screen needs them. */
public data class Session(val userId: String, val name: String, val email: String)
