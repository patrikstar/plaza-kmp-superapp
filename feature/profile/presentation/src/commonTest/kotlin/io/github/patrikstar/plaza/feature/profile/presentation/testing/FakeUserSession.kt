package io.github.patrikstar.plaza.feature.profile.presentation.testing

import io.github.patrikstar.plaza.feature.auth.api.Session
import io.github.patrikstar.plaza.feature.auth.api.UserSession
import io.github.patrikstar.plaza.shared.kernel.Country
import kotlinx.coroutines.flow.MutableStateFlow

/** Who is signed in, without the sign-in. */
internal class FakeUserSession(user: Session? = null) : UserSession {
    override val session = MutableStateFlow(user)

    override suspend fun updateUser(userId: String, name: String, email: String, country: Country?) = Unit

    override suspend fun signOut() {
        session.value = null
    }
}
