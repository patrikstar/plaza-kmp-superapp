package io.github.patrikstar.plaza.feature.accounts.domain

/** What a new card may be; an account can have any number of them (ADR-041 Amendment 4). The server checks it again. */
public object CardRules {
    public const val MAX_NAME_LENGTH: Int = 20

    public fun isNameTooLong(input: String): Boolean = input.trim().length > MAX_NAME_LENGTH

    /** Trimmed; `null` when blank: a card needs no name. */
    public fun normalizeName(input: String): String? = input.trim().ifEmpty { null }
}
