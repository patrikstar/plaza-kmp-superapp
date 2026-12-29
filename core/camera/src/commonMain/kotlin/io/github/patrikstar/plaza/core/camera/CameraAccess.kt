package io.github.patrikstar.plaza.core.camera

import androidx.compose.runtime.Composable

public enum class CameraLens { Back, Front }

/** May the app use the camera? */
public sealed interface CameraAccess {
    public data object Granted : CameraAccess

    /** The system is asking the user right now. */
    public data object Asking : CameraAccess

    /** [ask]: again, or in the system settings once the system no longer asks. */
    public class Denied(public val ask: () -> Unit) : CameraAccess

    /** No camera, or this client can't use it yet. */
    public data object Unavailable : CameraAccess
}

/** Asks for the permission when it's missing. */
@Composable
public expect fun rememberCameraAccess(): CameraAccess
