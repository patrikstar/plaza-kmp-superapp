package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.ic_arrow_back
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTint
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaRadius
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * How a mini-app looks on the main screen (ADR-022, ADR-041): its feature's `ui` module defines one, the assembler hands
 * them all to the main screen. [id] matches the mini-app's `MiniApp.id` in shared Kotlin; [tint] is its
 * own color, so the icons are told apart at a glance.
 */
public class MiniAppAppearance(
    public val id: String,
    public val title: StringResource,
    public val icon: DrawableResource,
    public val tint: PlazaTint,
)

/** The way to a mini-app from the main screen: a small icon with the title under it and a [badge] on its corner. */
@Composable
public fun MiniAppShortcut(
    appearance: MiniAppAppearance,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: Int = 0,
) {
    MiniAppShortcut(
        title = stringResource(appearance.title),
        icon = painterResource(appearance.icon),
        tint = appearance.tint,
        onClick = onClick,
        modifier = modifier,
        badge = badge,
    )
}

/** For previews and the catalog, where an icon isn't a [DrawableResource] of this module. */
@Composable
public fun MiniAppShortcut(
    title: String,
    icon: Painter,
    tint: PlazaTint,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badge: Int = 0,
) {
    Column(
        modifier = modifier
            .width(ShortcutWidth)
            .clip(RoundedCornerShape(PlazaRadius.md))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(vertical = PlazaSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xxs),
    ) {
        Box {
            Box(
                modifier = Modifier
                    .size(IconBadgeSize)
                    .background(tint.container, RoundedCornerShape(PlazaRadius.md)),
                contentAlignment = Alignment.Center,
            ) {
                // The title says what it is; the icon is decoration.
                Icon(painter = icon, contentDescription = null, tint = tint.content)
            }
            CountBadge(badge, Modifier.align(Alignment.TopEnd).offset(x = CountOffset, y = -CountOffset))
        }
        Text(
            text = title,
            style = PlazaTheme.typography.caption,
            color = PlazaTheme.colors.textPrimary,
            textAlign = TextAlign.Center,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val ShortcutWidth = 76.dp
private val IconBadgeSize = 56.dp
private val CountOffset = 8.dp

@Preview
@Composable
private fun MiniAppShortcutPreview() {
    PlazaTheme(darkTheme = true) {
        Row {
            val icon = painterResource(Res.drawable.ic_arrow_back)
            MiniAppShortcut(title = "Split", icon = icon, tint = PlazaTint.Indigo, onClick = {})
            MiniAppShortcut(title = "Exchange rates", icon = icon, tint = PlazaTint.Mint, onClick = {}, badge = 3)
        }
    }
}
