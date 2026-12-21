package io.github.patrikstar.plaza.feature.chat.domain

public data class ContactId(val value: String)

/**
 * Someone I can write to (ADR-031). Chat keeps its own people: a Split member is only a name inside a group, without
 * an account, so a contact is what a server's user is matched with later.
 *
 * @property groupName a Split group they are in, to tell two people with one name apart; `null` for the demo contacts.
 */
public data class Contact(
    val id: ContactId,
    val name: String,
    val groupName: String?,
)
