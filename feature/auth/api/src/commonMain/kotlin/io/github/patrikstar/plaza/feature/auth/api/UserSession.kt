package io.github.patrikstar.plaza.feature.auth.api

import io.github.patrikstar.plaza.shared.kernel.Country
import kotlinx.coroutines.flow.Flow

/** Who is signed in on this device, for a feature that is about that person (ADR-048): the profile. */
public interface UserSession {
    /**
     * The session kept on the device (ADR-028); `null` while signed out. It works offline, and becomes `null` by itself
     * when the server ends the session. The first value comes once the device's storage is read: the app waits for it
     * to choose its first screen.
     */
    public val session: Flow<Session?>

    /** The server's news about the user. Does nothing when [userId] isn't the one signed in (any more), and in a demo. */
    public suspend fun updateUser(userId: String, name: String, email: String, country: Country?)

    /**
     * Ends the [session] and erases what the app keeps on the device for the user. The server isn't told: the session
     * expires there by itself (ADR-033).
     */
    public suspend fun signOut()
}
