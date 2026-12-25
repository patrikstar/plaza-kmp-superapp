package io.github.patrikstar.plaza.feature.auth.data

import io.github.patrikstar.plaza.feature.auth.api.Session
import io.github.patrikstar.plaza.feature.auth.contract.SignedInUser
import io.github.patrikstar.plaza.feature.auth.contract.TokensResponse
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.protobuf.ProtoNumber

/**
 * The session file's schema (ADR-028, the format rules of ADR-025): field numbers are the format, never reused or
 * renumbered, every field has a default. Without a [refreshToken] nobody is signed in, which is also what a fresh
 * install reads. The file is encrypted (ADR-034).
 *
 * A plain class, not a data class: a generated `toString()` would put the tokens into any log line that mentions it.
 *
 * @property dataOwnerId whose data the app keeps on the device: outlives the session when the server ends it. Empty when
 *   that isn't known; then it belongs to nobody who signs in.
 * @property countryCode of residence. Empty when nobody is signed in, or in a file from before the app knew it.
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
internal class StoredSession(
    @ProtoNumber(1) val email: String = "",
    @ProtoNumber(2) val userId: String = "",
    @ProtoNumber(3) val name: String = "",
    @ProtoNumber(4) val accessToken: String = "",
    @ProtoNumber(5) val refreshToken: String = "",
    @ProtoNumber(6) val dataOwnerId: String = "",
    @ProtoNumber(7) val countryCode: String = "",
) {
    fun toSession(): Session? = if (refreshToken.isEmpty()) null else Session(userId, name, email)

    fun withTokens(tokens: TokensResponse) =
        StoredSession(email, userId, name, tokens.accessToken, tokens.refreshToken, dataOwnerId, countryCode)

    fun withUser(name: String, email: String, countryCode: String) =
        StoredSession(email, userId, name, accessToken, refreshToken, dataOwnerId, countryCode)

    /** The session ended by itself. The user didn't sign out, so their data waits for them. */
    fun ended() = StoredSession(dataOwnerId = dataOwnerId)

    companion object {
        val SignedOut = StoredSession()

        fun of(user: SignedInUser, tokens: TokensResponse) = StoredSession(
            email = user.email,
            userId = user.id,
            name = user.name,
            accessToken = tokens.accessToken,
            refreshToken = tokens.refreshToken,
            dataOwnerId = user.id,
            countryCode = user.country,
        )
    }
}
