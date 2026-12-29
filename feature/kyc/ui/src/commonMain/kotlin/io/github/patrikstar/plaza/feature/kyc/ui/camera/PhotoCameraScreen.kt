package io.github.patrikstar.plaza.feature.kyc.ui.camera

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.camera.CameraAccess
import io.github.patrikstar.plaza.core.camera.CameraLens
import io.github.patrikstar.plaza.core.camera.rememberCameraAccess
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButton
import io.github.patrikstar.plaza.core.designsystem.component.PlazaButtonStyle
import io.github.patrikstar.plaza.core.designsystem.component.PlazaScreenScaffold
import io.github.patrikstar.plaza.core.designsystem.component.StateMessage
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.kyc.presentation.form.KycPhotoKind
import io.github.patrikstar.plaza.feature.kyc.ui.form.title
import io.github.patrikstar.plaza.feature.kyc.ui.resources.Res
import io.github.patrikstar.plaza.feature.kyc.ui.resources.camera_allow
import io.github.patrikstar.plaza.feature.kyc.ui.resources.camera_check
import io.github.patrikstar.plaza.feature.kyc.ui.resources.camera_check_selfie
import io.github.patrikstar.plaza.feature.kyc.ui.resources.camera_denied_body
import io.github.patrikstar.plaza.feature.kyc.ui.resources.camera_denied_title
import io.github.patrikstar.plaza.feature.kyc.ui.resources.camera_failed
import io.github.patrikstar.plaza.feature.kyc.ui.resources.camera_hint_back
import io.github.patrikstar.plaza.feature.kyc.ui.resources.camera_hint_front
import io.github.patrikstar.plaza.feature.kyc.ui.resources.camera_hint_selfie
import io.github.patrikstar.plaza.feature.kyc.ui.resources.camera_picture
import io.github.patrikstar.plaza.feature.kyc.ui.resources.camera_retake
import io.github.patrikstar.plaza.feature.kyc.ui.resources.camera_take
import io.github.patrikstar.plaza.feature.kyc.ui.resources.camera_unavailable_body
import io.github.patrikstar.plaza.feature.kyc.ui.resources.camera_unavailable_title
import io.github.patrikstar.plaza.feature.kyc.ui.resources.camera_use
import io.github.patrikstar.plaza.feature.kyc.ui.resources.ic_kyc
import org.jetbrains.compose.resources.decodeToImageBitmap
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Takes one photo: aim, look at it, use it or take it again. The picture is kept in memory only, so a rotation goes back
 * to aiming.
 */
@Composable
internal fun PhotoCameraScreen(
    kind: KycPhotoKind,
    onConfirm: (jpeg: ByteArray) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    PlazaScreenScaffold(
        title = stringResource(kind.title),
        modifier = modifier,
        onBack = onBack,
        isTitleLarge = false,
    ) { contentPadding ->
        when (val access = rememberCameraAccess()) {
            CameraAccess.Granted -> Camera(kind, onConfirm, contentPadding)
            // The system's dialog is over this screen.
            CameraAccess.Asking -> Unit
            is CameraAccess.Denied -> StateMessage(
                title = stringResource(Res.string.camera_denied_title),
                body = stringResource(Res.string.camera_denied_body),
                contentPadding = contentPadding,
                icon = painterResource(Res.drawable.ic_kyc),
                action = { PlazaButton(text = stringResource(Res.string.camera_allow), onClick = access.ask) },
            )
            CameraAccess.Unavailable -> StateMessage(
                title = stringResource(Res.string.camera_unavailable_title),
                body = stringResource(Res.string.camera_unavailable_body),
                contentPadding = contentPadding,
                icon = painterResource(Res.drawable.ic_kyc),
            )
        }
    }
}

@Composable
private fun Camera(kind: KycPhotoKind, onConfirm: (ByteArray) -> Unit, contentPadding: PaddingValues) {
    var picture by remember { mutableStateOf<ByteArray?>(null) }
    var shutter by remember { mutableIntStateOf(0) }
    var isTaking by remember { mutableStateOf(false) }
    var hasFailed by remember { mutableStateOf(false) }

    CameraLayout(
        hint = stringResource(
            when {
                hasFailed -> Res.string.camera_failed
                picture == null -> kind.hint
                kind == KycPhotoKind.Selfie -> Res.string.camera_check_selfie
                else -> Res.string.camera_check
            },
        ),
        contentPadding = contentPadding,
        viewport = {
            val taken = picture
            if (taken == null) {
                CameraView(
                    lens = if (kind == KycPhotoKind.Selfie) CameraLens.Front else CameraLens.Back,
                    shutter = shutter,
                    onPicture = { jpeg ->
                        picture = jpeg
                        hasFailed = jpeg == null
                        isTaking = false
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                AimingFrame(kind, Modifier.fillMaxSize())
            } else {
                Image(
                    bitmap = remember(taken) { taken.decodeToImageBitmap() },
                    contentDescription = stringResource(Res.string.camera_picture),
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Fit,
                )
            }
        },
        buttons = {
            val taken = picture
            if (taken == null) {
                PlazaButton(
                    text = stringResource(Res.string.camera_take),
                    onClick = {
                        isTaking = true
                        shutter++
                    },
                    modifier = Modifier.fillMaxWidth(),
                    enabled = !isTaking,
                )
            } else {
                PlazaButton(
                    text = stringResource(Res.string.camera_use),
                    onClick = { onConfirm(taken) },
                    modifier = Modifier.fillMaxWidth(),
                )
                PlazaButton(
                    text = stringResource(Res.string.camera_retake),
                    onClick = {
                        // The camera view starts anew, and must not take a picture by itself.
                        shutter = 0
                        picture = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    style = PlazaButtonStyle.Secondary,
                )
            }
        },
    )
}

@Composable
private fun CameraLayout(
    hint: String,
    contentPadding: PaddingValues,
    viewport: @Composable () -> Unit,
    buttons: @Composable () -> Unit,
) {
    BoxWithConstraints(Modifier.fillMaxSize().padding(contentPadding)) {
        if (maxWidth > maxHeight) {
            Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.md)) {
                Viewport(Modifier.weight(2f).fillMaxHeight(), viewport)
                Column(
                    modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs),
                ) {
                    Hint(hint)
                    buttons()
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xs)) {
                Hint(hint)
                Viewport(Modifier.weight(1f).fillMaxWidth(), viewport)
                buttons()
            }
        }
    }
}

@Composable
private fun Hint(text: String) {
    Text(
        text = text,
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        style = PlazaTheme.typography.body,
        color = PlazaTheme.colors.textSecondary,
    )
}

@Composable
private fun Viewport(modifier: Modifier, content: @Composable () -> Unit) {
    Box(
        modifier = modifier.clip(RoundedCornerShape(PlazaRadius.lg)).background(Color.Black),
        contentAlignment = Alignment.Center,
    ) { content() }
}

/** Where the document or the face belongs. Only helps to aim: the whole picture is sent. */
@Composable
private fun AimingFrame(kind: KycPhotoKind, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        val (share, ratio) = if (kind ==
            KycPhotoKind.Selfie
        ) {
            FACE_SHARE to FACE_RATIO
        } else {
            DOCUMENT_SHARE to DOCUMENT_RATIO
        }
        // Whichever side of the view is the tighter one.
        val width = minOf(size.width, size.height * ratio) * share
        val frame = Size(width, width / ratio)
        val bounds = Rect(center = center, radius = 0f).inflate(frame)
        val outline = Path().apply {
            if (kind == KycPhotoKind.Selfie) {
                addOval(bounds)
            } else {
                addRoundRect(RoundRect(bounds, CornerRadius(PlazaRadius.md.toPx())))
            }
        }
        clipPath(outline, ClipOp.Difference) { drawRect(Shade) }
        drawPath(outline, Color.White, style = Stroke(width = 2.dp.toPx()))
    }
}

private fun Rect.inflate(size: Size) =
    Rect(left - size.width / 2, top - size.height / 2, right + size.width / 2, bottom + size.height / 2)

private val KycPhotoKind.hint
    get() = when (this) {
        KycPhotoKind.DocumentFront -> Res.string.camera_hint_front
        KycPhotoKind.DocumentBack -> Res.string.camera_hint_back
        KycPhotoKind.Selfie -> Res.string.camera_hint_selfie
    }

/** Width to height of an ID card (ISO/IEC 7810 ID-1); a passport's page is a little taller. */
private const val DOCUMENT_RATIO = 1.586f
private const val DOCUMENT_SHARE = 0.9f
private const val FACE_RATIO = 0.77f
private const val FACE_SHARE = 0.65f
private val Shade = Color.Black.copy(alpha = 0.5f)

@Preview
@Composable
private fun PhotoCameraPreview() {
    PlazaTheme(darkTheme = false) {
        CameraLayout(
            hint = "Fit the front of your document into the frame.",
            contentPadding = PaddingValues(PlazaSpacing.md),
            viewport = { AimingFrame(KycPhotoKind.DocumentFront, Modifier.fillMaxSize()) },
            buttons = { PlazaButton("Take the photo", onClick = {}, modifier = Modifier.fillMaxWidth()) },
        )
    }
}
