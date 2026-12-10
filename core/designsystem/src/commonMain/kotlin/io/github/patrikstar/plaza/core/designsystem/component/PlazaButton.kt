package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing

public enum class PlazaButtonStyle { Primary, Secondary }

/** Material minimum touch target on Android (iOS uses 44pt — handled natively in SwiftUI). */
private val MinTouchTarget = 48.dp

/**
 * Plaza button: a thin wrapper over Material 3 buttons with brand shape, padding and type.
 * At most one [PlazaButtonStyle.Primary] per screen.
 */
@Composable
public fun PlazaButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    style: PlazaButtonStyle = PlazaButtonStyle.Primary,
    enabled: Boolean = true,
) {
    val shape = RoundedCornerShape(PlazaRadius.md)
    val padding = PaddingValues(horizontal = PlazaSpacing.lg, vertical = PlazaSpacing.sm)
    val sizedModifier = modifier.heightIn(min = MinTouchTarget)
    val label: @Composable () -> Unit = { Text(text = text, style = PlazaTheme.typography.label) }

    when (style) {
        PlazaButtonStyle.Primary -> Button(
            onClick = onClick,
            modifier = sizedModifier,
            enabled = enabled,
            shape = shape,
            contentPadding = padding,
            colors = ButtonDefaults.buttonColors(
                containerColor = PlazaTheme.colors.brandPrimary,
                contentColor = PlazaTheme.colors.onBrand,
            ),
        ) { label() }

        PlazaButtonStyle.Secondary -> OutlinedButton(
            onClick = onClick,
            modifier = sizedModifier,
            enabled = enabled,
            shape = shape,
            contentPadding = padding,
            border = BorderStroke(1.dp, PlazaTheme.colors.borderSubtle),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = PlazaTheme.colors.textPrimary),
        ) { label() }
    }
}

@Preview
@Composable
private fun PlazaButtonPreview() {
    PlazaTheme(darkTheme = true) {
        Column {
            PlazaButton(text = "Add expense", onClick = {})
            PlazaButton(text = "Settle up", onClick = {}, style = PlazaButtonStyle.Secondary)
        }
    }
}
