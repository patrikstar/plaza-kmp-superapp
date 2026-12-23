package io.github.patrikstar.plaza.server.common

import java.time.LocalDate
import java.util.UUID

/** What somebody said about themselves when they signed up; nobody has checked it. A plain class: it must not be logged. */
class RegisteredPerson(val firstName: String, val lastName: String, val birthDate: LocalDate)

/** `server:auth` implements it, so that the identity check doesn't ask again. */
fun interface RegisteredPersons {
    /** `null` for an account from before sign-up asked for it. */
    suspend fun find(userId: UUID): RegisteredPerson?
}
