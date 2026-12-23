package io.github.patrikstar.plaza.server.common

import io.github.patrikstar.plaza.shared.kernel.Country
import java.time.LocalDate
import java.util.UUID

/**
 * What somebody said about themselves; nobody has checked it. An account from before sign-up asked for it has only a
 * country. A plain class: it must not be logged.
 */
class RegisteredPerson(
    val firstName: String?,
    val lastName: String?,
    val birthDate: LocalDate?,
    val country: Country,
)

/** `server:auth` implements it, so that the identity check doesn't ask again. */
fun interface RegisteredPersons {
    /** `null` when there is no such account. */
    suspend fun find(userId: UUID): RegisteredPerson?
}
