package io.github.patrikstar.plaza.feature.profile.data

import io.github.patrikstar.plaza.feature.auth.api.Session
import io.github.patrikstar.plaza.feature.auth.api.UserSession
import io.github.patrikstar.plaza.shared.kernel.Country
import kotlinx.coroutines.flow.MutableStateFlow

/** Who is signed in, without the sign-in. */
internal class FakeUserSession(user: Session? = null) : UserSession {
    override val session = MutableStateFlow(user)
    val updates = mutableListOf<String>()

    override suspend fun updateUser(userId: String, name: String, email: String, country: Country?) {
        updates += "$userId $name $email ${country?.code}"
    }

    override suspend fun signOut() {
        session.value = null
    }
}
