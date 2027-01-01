package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.alexzhirkevich.qrose.rememberQrCodePainter
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing

/**
 * A QR code that says [text], as wide as it may be. Dark on light with a margin in either theme: many scanners don't read an
 * inverted one.
 */
@Composable
public fun QrCode(text: String, contentDescription: String, modifier: Modifier = Modifier) {
    Image(
        painter = rememberQrCodePainter(text),
        contentDescription = contentDescription,
        modifier = modifier
            .widthIn(max = 320.dp)
            .fillMaxWidth()
            .aspectRatio(1f)
            .background(Color.White, RoundedCornerShape(PlazaRadius.lg))
            .padding(PlazaSpacing.lg),
    )
}

@Preview
@Composable
private fun QrCodePreview() {
    PlazaTheme(darkTheme = true) { QrCode("plaza://tickets/kJ3x9fQ2LmN8vR5tYw1ZbA", "QR code") }
}
