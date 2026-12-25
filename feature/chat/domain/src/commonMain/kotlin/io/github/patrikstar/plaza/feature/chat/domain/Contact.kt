package io.github.patrikstar.plaza.feature.chat.domain

/** The person's user id on the server. */
public data class ContactId(val value: String)

/**
 * Someone I can write to (ADR-035): I added them by their email, met them elsewhere in Plaza, or they wrote to me.
 *
 * @property email tells two people with one name apart; `null` unless I added them by it (ADR-050).
 */
public data class Contact(
    val id: ContactId,
    val name: String,
    val email: String?,
)
