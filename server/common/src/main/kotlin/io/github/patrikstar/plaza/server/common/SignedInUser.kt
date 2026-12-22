package io.github.patrikstar.plaza.server.common

import io.ktor.server.application.ApplicationCall
import io.ktor.server.auth.principal
import java.util.UUID

/** Who sent the request, from its access token. Set on every route inside `authenticate(ACCESS_TOKEN)`. */
data class SignedInUser(val id: UUID)

/** The name of the authentication that reads access tokens; `server:auth` implements it, other features use it. */
const val ACCESS_TOKEN: String = "access-token"

fun ApplicationCall.signedInUser(): SignedInUser =
    checkNotNull(principal<SignedInUser>()) { "The route isn't inside authenticate(ACCESS_TOKEN)" }
