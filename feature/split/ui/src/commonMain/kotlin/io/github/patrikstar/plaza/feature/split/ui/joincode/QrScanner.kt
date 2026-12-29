package io.github.patrikstar.plaza.feature.split.ui.joincode

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * What the back camera sees, filling the view; needs the permission for the camera. Nothing it sees leaves the phone.
 *
 * @param onCode the text of every QR code in the picture, again and again while it is there.
 */
@Composable
internal expect fun QrScanner(onCode: (String) -> Unit, modifier: Modifier = Modifier)
