package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.ic_arrow_back
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * How a mini-app looks on Home (ADR-022): its feature's `ui` module defines one, the assembler hands them all to
 * Home. [id] matches the mini-app's `MiniApp.id` in shared Kotlin.
 */
public class MiniAppAppearance(
    public val id: String,
    public val title: StringResource,
    public val icon: DrawableResource,
)

/** A mini-app's tile on Home: a square card with the icon on a brand badge, the title under it, and a [badge]. */
@Composable
public fun MiniAppTile(
    appearance: MiniAppAppearance,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: Int = 0,
) {
    MiniAppTile(
        title = stringResource(appearance.title),
        icon = painterResource(appearance.icon),
        onClick = onClick,
        modifier = modifier,
        badge = badge,
    )
}

/** For previews and the catalog, where an icon isn't a [DrawableResource] of this module. */
@Composable
public fun MiniAppTile(
    title: String,
    icon: Painter,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: Int = 0,
) {
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(PlazaRadius.lg),
        color = PlazaTheme.colors.surfaceDefault,
        contentColor = PlazaTheme.colors.textPrimary,
        border = BorderStroke(1.dp, PlazaTheme.colors.borderSubtle),
    ) {
        Column(
            modifier = Modifier.padding(PlazaSpacing.md),
            verticalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        ) {
            Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                Box(
                    modifier = Modifier
                        .size(IconBadgeSize)
                        .background(PlazaTheme.colors.brandPrimary, RoundedCornerShape(PlazaRadius.md)),
                    contentAlignment = Alignment.Center,
                ) {
                    // The title says what the tile is; the icon is decoration.
                    Icon(painter = icon, contentDescription = null, tint = PlazaTheme.colors.onBrand)
                }
                CountBadge(badge)
            }
            Text(
                text = title,
                style = PlazaTheme.typography.title,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

private val IconBadgeSize = 48.dp

@Preview
@Composable
private fun MiniAppTilePreview() {
    PlazaTheme(darkTheme = true) {
        MiniAppTile(title = "Split", icon = painterResource(Res.drawable.ic_arrow_back), onClick = {}, badge = 3)
    }
}
