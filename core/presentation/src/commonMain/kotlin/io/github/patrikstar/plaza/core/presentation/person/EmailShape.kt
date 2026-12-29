package io.github.patrikstar.plaza.core.presentation.person

private val emailShape = Regex("""[^\s@]+@[^\s@]+\.[^\s@.]+""")

/** For somebody else's email, without spaces around it. Only typos: whether they have an account is for the server to say. */
public fun String.isEmailShaped(): Boolean = emailShape.matches(this)
