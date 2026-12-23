package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.ic_lock
import io.github.patrikstar.plaza.core.designsystem.resources.ic_settings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTint
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource

/**
 * How a tab looks (ADR-045): its feature's `ui` module defines one, the assembler hands them all to the shell. [id]
 * matches the tab's `AppTab.id` in shared Kotlin.
 */
public class TabAppearance(
    public val id: String,
    public val title: StringResource,
    public val icon: DrawableResource,
)

/** One tab of a [PlazaTabBar]; [badge] is the number on its icon, `0` for none. */
public class PlazaTab(
    public val title: String,
    public val icon: Painter,
    public val isSelected: Boolean,
    public val badge: Int,
    public val onClick: () -> Unit,
)

/** The bar at the bottom of the root screens. Includes the system's navigation bar. */
@Composable
public fun PlazaTabBar(tabs: List<PlazaTab>, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth().background(PlazaTheme.colors.surfaceDefault)) {
        HorizontalDivider(color = PlazaTheme.colors.borderSubtle)
        Row(Modifier.navigationBarsPadding().selectableGroup()) {
            tabs.forEach { tab -> TabItem(tab, Modifier.weight(1f)) }
        }
    }
}

@Composable
private fun TabItem(tab: PlazaTab, modifier: Modifier = Modifier) {
    val content = if (tab.isSelected) PlazaTint.Indigo.content else PlazaTheme.colors.textSecondary
    Column(
        modifier = modifier
            .selectable(selected = tab.isSelected, role = Role.Tab, onClick = tab.onClick)
            .padding(vertical = PlazaSpacing.xs),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xxs),
    ) {
        Box {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(width = PillWidth, height = PillHeight)
                    .background(if (tab.isSelected) PlazaTint.Indigo.container else Color.Transparent, CircleShape),
            ) {
                // The title says what it is; the icon is decoration.
                Icon(tab.icon, contentDescription = null, tint = content)
            }
            CountBadge(tab.badge, Modifier.align(Alignment.TopCenter).offset(x = BadgeOffsetX, y = -BadgeOffsetY))
        }
        Text(
            text = tab.title,
            style = PlazaTheme.typography.caption,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val PillWidth = 60.dp
private val PillHeight = 32.dp
private val BadgeOffsetX = 14.dp
private val BadgeOffsetY = 4.dp

@Preview
@Composable
private fun PlazaTabBarPreview() {
    PlazaTheme(darkTheme = true) {
        PlazaTabBar(
            listOf(
                PlazaTab("Account", painterResource(Res.drawable.ic_lock), isSelected = true, badge = 0, onClick = {}),
                PlazaTab(
                    "Settings",
                    painterResource(
                        Res.drawable.ic_settings,
                    ),
                    isSelected = false,
                    badge = 3,
                    onClick = {
                    },
                ),
            ),
        )
    }
}
