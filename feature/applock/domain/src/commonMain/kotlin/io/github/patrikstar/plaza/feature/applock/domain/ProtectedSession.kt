package io.github.patrikstar.plaza.feature.applock.domain

import kotlinx.coroutines.flow.Flow

/** The session behind the lock. The lock knows no other feature (ADR-004): the app graph implements this with Auth. */
public interface ProtectedSession {
    /** `false` while signed out and during a demo: there is nothing to protect. */
    public val isActive: Flow<Boolean>

    /** Keeps the person's data on the device. Returns once the signed-out app is what the user would see. */
    public suspend fun end()
}
