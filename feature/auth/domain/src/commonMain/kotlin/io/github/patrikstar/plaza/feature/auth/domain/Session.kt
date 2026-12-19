package io.github.patrikstar.plaza.feature.auth.domain

/** A signed-in user. Tokens join it with the server (M6, ADR-001); the session model is shaped for them. */
public data class Session(val email: String)

/** Credentials shown on the sign-in screen so anyone can try the app without an account. */
public data class DemoAccount(val email: String, val password: String)
