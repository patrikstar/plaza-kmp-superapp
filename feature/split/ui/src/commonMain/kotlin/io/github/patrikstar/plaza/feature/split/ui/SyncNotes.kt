package io.github.patrikstar.plaza.feature.split.ui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.split.ui.resources.Res
import io.github.patrikstar.plaza.feature.split.ui.resources.lost_changes_body
import io.github.patrikstar.plaza.feature.split.ui.resources.lost_changes_group_gone
import io.github.patrikstar.plaza.feature.split.ui.resources.lost_changes_seen
import io.github.patrikstar.plaza.feature.split.ui.resources.lost_changes_title
import io.github.patrikstar.plaza.feature.split.ui.resources.unsent
import org.jetbrains.compose.resources.stringResource

/** A row's second line, also saying that the server doesn't know yet (ADR-053). */
@Composable
internal fun withSendingState(text: String, isUnsent: Boolean): String =
    if (isUnsent) "$text · ${stringResource(Res.string.unsent)}" else text

/** Something I did wasn't taken by the server. Stays until it is read: it is about money. */
@Composable
internal fun LostChangesCard(
    groupName: String,
    isGroupGone: Boolean,
    onSeen: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val body = if (isGroupGone) Res.string.lost_changes_group_gone else Res.string.lost_changes_body
    PlazaCard(modifier.fillMaxWidth()) {
        Text(stringResource(Res.string.lost_changes_title), style = PlazaTheme.typography.headline)
        Text(
            text = stringResource(body, groupName),
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textSecondary,
            modifier = Modifier.padding(top = PlazaSpacing.xs),
        )
        TextButton(onClick = onSeen) {
            Text(stringResource(Res.string.lost_changes_seen), style = PlazaTheme.typography.label)
        }
    }
}
