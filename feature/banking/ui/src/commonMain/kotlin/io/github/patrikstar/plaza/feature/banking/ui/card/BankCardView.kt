package io.github.patrikstar.plaza.feature.banking.ui.card

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.banking.presentation.CardFace
import io.github.patrikstar.plaza.feature.banking.ui.cardAccessibilityLabel
import io.github.patrikstar.plaza.feature.banking.ui.networkName
import io.github.patrikstar.plaza.feature.banking.ui.resources.Res
import io.github.patrikstar.plaza.feature.banking.ui.resources.card_cvv_label
import io.github.patrikstar.plaza.feature.banking.ui.resources.card_expiry_label
import io.github.patrikstar.plaza.feature.banking.ui.resources.card_frozen
import org.jetbrains.compose.resources.stringResource

/**
 * A payment card drawn in Compose (ADR-029): no images, colors from the design system's tokens. [isFlipped] turns it
 * over in 3D to its back (the CVV). A frozen card is drawn muted, with a label, never by color alone.
 *
 * Screen readers hear one sentence ([cardAccessibilityLabel]) and never the full number.
 */
@Composable
internal fun BankCardView(
    face: CardFace,
    modifier: Modifier = Modifier,
    isFlipped: Boolean = false,
    onClick: (() -> Unit)? = null,
    onClickLabel: String? = null,
) {
    val rotation by animateFloatAsState(targetValue = if (isFlipped) HALF_TURN else 0f, label = "card flip")
    val shape = RoundedCornerShape(PlazaRadius.xl)
    val label = cardAccessibilityLabel(face)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(CARD_ASPECT_RATIO)
            .graphicsLayer {
                rotationY = rotation
                cameraDistance = CAMERA_DISTANCE * density
            }
            .clip(shape)
            .background(cardBrush(face))
            .then(if (onClick != null) Modifier.clickable(onClickLabel = onClickLabel, onClick = onClick) else Modifier)
            .clearAndSetSemantics {
                contentDescription = label
                if (onClick != null) role = Role.Button
            },
    ) {
        if (rotation <= QUARTER_TURN) {
            CardFront(face)
        } else {
            // The back is drawn turned once more, so it doesn't read mirrored.
            CardBack(face, Modifier.graphicsLayer { rotationY = HALF_TURN })
        }
        if (face.isFrozen) FrozenBadge(Modifier.align(Alignment.Center))
    }
}

@Composable
private fun CardFront(face: CardFace) {
    val onCard = PlazaTheme.colors.onBrand
    Column(
        modifier = Modifier.fillMaxSize().padding(PlazaSpacing.md),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Chip()
            Spacer(Modifier.weight(1f))
            Text(networkName(face.networkKey), style = PlazaTheme.typography.title, color = onCard)
        }
        Text(
            text = face.number,
            style = PlazaTheme.typography.headline.copy(fontFamily = FontFamily.Monospace),
            color = onCard,
            maxLines = 1,
        )
        Row(verticalAlignment = Alignment.Bottom) {
            Text(face.holder, style = PlazaTheme.typography.label, color = onCard, modifier = Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    stringResource(Res.string.card_expiry_label),
                    style = PlazaTheme.typography.caption,
                    color = onCard,
                )
                Text(face.expiry, style = PlazaTheme.typography.label, color = onCard)
            }
        }
    }
}

@Composable
private fun CardBack(face: CardFace, modifier: Modifier = Modifier) {
    val colors = PlazaTheme.colors
    Column(modifier = modifier.fillMaxSize().padding(vertical = PlazaSpacing.lg)) {
        // The magnetic stripe.
        Spacer(Modifier.fillMaxWidth().height(40.dp).background(colors.textPrimary))
        Spacer(Modifier.height(PlazaSpacing.md))
        Row(
            modifier = Modifier.padding(horizontal = PlazaSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Spacer(
                Modifier
                    .weight(1f)
                    .height(32.dp)
                    .clip(RoundedCornerShape(PlazaRadius.sm))
                    .background(colors.surfaceMuted),
            )
            Spacer(Modifier.width(PlazaSpacing.sm))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    stringResource(Res.string.card_cvv_label),
                    style = PlazaTheme.typography.caption,
                    color = colors.onBrand,
                )
                Text(
                    face.cvv,
                    style = PlazaTheme.typography.title.copy(fontFamily = FontFamily.Monospace),
                    color = colors.onBrand,
                )
            }
        }
    }
}

/** The contact chip: a plain rounded square, enough to read as a card. */
@Composable
private fun Chip() {
    Spacer(
        Modifier
            .size(width = 36.dp, height = 28.dp)
            .clip(RoundedCornerShape(PlazaRadius.sm))
            .background(PlazaTheme.colors.onBrand.copy(alpha = CHIP_ALPHA)),
    )
}

@Composable
private fun FrozenBadge(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(Res.string.card_frozen),
        style = PlazaTheme.typography.label,
        color = PlazaTheme.colors.textPrimary,
        modifier = modifier
            .clip(RoundedCornerShape(PlazaRadius.md))
            .background(PlazaTheme.colors.surfaceRaised)
            .padding(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.xs),
    )
}

/** Each network has its own colors, from the chart palette, so two cards are told apart at a glance. */
@Composable
private fun cardBrush(face: CardFace): Brush {
    val colors = PlazaTheme.colors
    val (start, end) = when (face.networkKey) {
        "mastercard" -> colors.chartSeries3 to colors.chartSeries5
        else -> colors.brandPrimary to colors.chartSeries1
    }
    return if (face.isFrozen) {
        Brush.linearGradient(listOf(colors.surfaceMuted, colors.textSecondary))
    } else {
        Brush.linearGradient(listOf(start, end.mix(start)))
    }
}

/** Halfway between two colors: a softer gradient than the two palette colors side by side. */
private fun Color.mix(other: Color): Color = Color(
    red = (red + other.red) / 2,
    green = (green + other.green) / 2,
    blue = (blue + other.blue) / 2,
    alpha = 1f,
)

/** ISO/IEC 7810 ID-1, the size of every payment card. */
private const val CARD_ASPECT_RATIO = 85.6f / 53.98f
private const val HALF_TURN = 180f
private const val QUARTER_TURN = 90f
private const val CAMERA_DISTANCE = 12f
private const val CHIP_ALPHA = 0.6f

internal val previewFace = CardFace(
    id = "visa",
    networkKey = "visa",
    number = "•••• 4821",
    expiry = "08/29",
    cvv = "•••",
    holder = "PLAZA CUSTOMER",
    isFrozen = false,
)

@Preview
@Composable
private fun BankCardPreview() {
    PlazaTheme(darkTheme = true) { BankCardView(previewFace) }
}

@Preview
@Composable
private fun BankCardBackPreview() {
    PlazaTheme(darkTheme = false) {
        BankCardView(previewFace.copy(networkKey = "mastercard", cvv = "417"), isFlipped = true)
    }
}

@Preview
@Composable
private fun BankCardFrozenPreview() {
    PlazaTheme(darkTheme = true) { BankCardView(previewFace.copy(isFrozen = true)) }
}
