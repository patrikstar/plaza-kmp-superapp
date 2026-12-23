package io.github.patrikstar.plaza.feature.applock.ui.pin

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.applock.presentation.PinEntry
import io.github.patrikstar.plaza.feature.applock.presentation.PinError
import io.github.patrikstar.plaza.feature.applock.ui.resources.Res
import io.github.patrikstar.plaza.feature.applock.ui.resources.biometrics_ask
import io.github.patrikstar.plaza.feature.applock.ui.resources.ic_backspace
import io.github.patrikstar.plaza.feature.applock.ui.resources.ic_fingerprint
import io.github.patrikstar.plaza.feature.applock.ui.resources.pin_backspace
import io.github.patrikstar.plaza.feature.applock.ui.resources.pin_entered
import io.github.patrikstar.plaza.feature.applock.ui.resources.pin_error_mismatch
import io.github.patrikstar.plaza.feature.applock.ui.resources.pin_error_wrong
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

private val KeySize = 72.dp
private val DotSize = 16.dp

/**
 * A PIN and its own keyboard: the system's one may be another app's, and it would cover half the screen.
 *
 * @param onBiometrics `null` where they can't be used.
 */
@Composable
internal fun PinPad(
    title: String,
    pin: PinEntry,
    onDigit: (Int) -> Unit,
    onBackspace: () -> Unit,
    onBiometrics: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.md),
        modifier = modifier,
    ) {
        Text(
            title,
            style = PlazaTheme.typography.title,
            color = PlazaTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Dots(pin)
        // Always there, so the keys don't move when an error comes.
        Text(
            text = pin.error?.let { errorText(it) }.orEmpty(),
            style = PlazaTheme.typography.caption,
            color = MaterialTheme.colorScheme.error,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        )
        for (row in DigitRows) {
            KeyRow { row.forEach { digit -> DigitKey(digit, onDigit) } }
        }
        KeyRow {
            if (onBiometrics != null) {
                IconKey(Res.drawable.ic_fingerprint, stringResource(Res.string.biometrics_ask), onBiometrics)
            } else {
                Spacer(Modifier.size(KeySize))
            }
            DigitKey(0, onDigit)
            IconKey(Res.drawable.ic_backspace, stringResource(Res.string.pin_backspace), onBackspace)
        }
    }
}

private val DigitRows = listOf(1..3, 4..6, 7..9)

@Composable
private fun KeyRow(keys: @Composable () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.lg)) { keys() }
}

@Composable
private fun Dots(pin: PinEntry) {
    val entered = stringResource(Res.string.pin_entered, pin.enteredDigits, pin.length)
    Row(
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.md),
        modifier = Modifier.clearAndSetSemantics {
            contentDescription = entered
            liveRegion = LiveRegionMode.Polite
        },
    ) {
        repeat(pin.length) { index ->
            val color = if (pin.error != null) MaterialTheme.colorScheme.error else PlazaTheme.colors.brandPrimary
            Box(
                if (index < pin.enteredDigits) {
                    Modifier.size(DotSize).background(color, CircleShape)
                } else {
                    Modifier.size(DotSize).border(2.dp, color, CircleShape)
                },
            )
        }
    }
}

@Composable
private fun DigitKey(digit: Int, onDigit: (Int) -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(KeySize)
            .clip(CircleShape)
            .background(PlazaTheme.colors.surfaceMuted)
            .clickable(role = Role.Button) { onDigit(digit) },
    ) {
        Text(digit.toString(), style = PlazaTheme.typography.headline, color = PlazaTheme.colors.textPrimary)
    }
}

@Composable
private fun IconKey(icon: DrawableResource, description: String, onClick: () -> Unit) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier.size(KeySize).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
    ) {
        Icon(painterResource(icon), description, tint = PlazaTheme.colors.textPrimary)
    }
}

@Composable
private fun errorText(error: PinError): String = when (error) {
    is PinError.Wrong -> stringResource(Res.string.pin_error_wrong, error.attemptsLeft)
    PinError.Mismatch -> stringResource(Res.string.pin_error_mismatch)
}

@Preview
@Composable
private fun PinPadPreview() {
    PlazaTheme(darkTheme = false) {
        PinPad("Repeat the PIN", PinEntry(enteredDigits = 3), onDigit = {}, onBackspace = {}, onBiometrics = {})
    }
}
