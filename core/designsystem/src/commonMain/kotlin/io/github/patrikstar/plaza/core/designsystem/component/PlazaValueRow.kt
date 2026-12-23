package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.ic_chevron
import io.github.patrikstar.plaza.core.designsystem.resources.ic_lock
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_locked
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A row of a [PlazaRowGroup] that shows what is set: a small [label] with the [value] under it.
 *
 * @param onClick opens the way to change it, which an arrow tells; `null` for a value that only shows.
 * @param isLocked a lock at the end: it could be changed before, but not any more.
 */
@Composable
public fun PlazaValueRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    isLocked: Boolean = false,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier.semantics(mergeDescendants = true) {}
                },
            )
            .heightIn(min = MinRowHeight)
            .padding(horizontal = PlazaSpacing.md, vertical = PlazaSpacing.sm),
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(label, style = PlazaTheme.typography.caption, color = PlazaTheme.colors.textSecondary)
            Text(value, style = PlazaTheme.typography.body, color = PlazaTheme.colors.textPrimary)
        }
        when {
            isLocked -> Icon(
                painter = painterResource(Res.drawable.ic_lock),
                contentDescription = stringResource(Res.string.plaza_locked),
                tint = PlazaTheme.colors.textSecondary,
            )
            onClick != null -> Icon(
                painter = painterResource(Res.drawable.ic_chevron),
                contentDescription = null,
                tint = PlazaTheme.colors.textSecondary,
            )
        }
    }
}

private val MinRowHeight = 56.dp

@Preview
@Composable
private fun PlazaValueRowPreview() {
    PlazaTheme(darkTheme = true) {
        PlazaRowGroup(listOf(true, false)) { isLocked ->
            PlazaValueRow("Name", "Olena Koval", onClick = if (isLocked) null else ({}), isLocked = isLocked)
        }
    }
}
