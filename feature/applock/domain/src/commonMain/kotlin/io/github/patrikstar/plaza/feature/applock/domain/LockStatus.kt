package io.github.patrikstar.plaza.feature.applock.domain

/** What stands between the user and the screens. */
public sealed interface LockStatus {
    public data object Open : LockStatus

    /** Nobody has touched the app for [AppLock.ASK_AFTER]: "Are you still here?" */
    public data class Asking(val secondsLeft: Int) : LockStatus

    /** Only the PIN or biometrics lead back. */
    public data object Locked : LockStatus

    /** The session is ending: nothing of it may be seen until the intro has taken over. */
    public data object Closing : LockStatus
}
