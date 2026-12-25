package io.github.patrikstar.plaza.feature.chat.domain

/** Error codes of Chat (the ADR-009 catalog), as the server sends them. */
public object ChatErrorCodes {
    /** Nobody has an account with this email, or this id. */
    public const val PERSON_NOT_FOUND: String = "chat.person.not_found"

    /** It is my own email. */
    public const val PERSON_IS_ME: String = "chat.person.is_me"
}
