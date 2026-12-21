package io.github.patrikstar.plaza.core.designsystem.component

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.resources.Res
import io.github.patrikstar.plaza.core.designsystem.resources.plaza_cancel
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import kotlin.math.max
import org.jetbrains.compose.resources.stringResource

/** Height of the header row: the Material 3 small app bar is 64dp; a sheet header sits under the drag handle. */
private val HeaderMinHeight = 56.dp

/**
 * The top row of a form shown in a bottom sheet: Cancel at the start, the title centered, the confirm action (Save)
 * at the end — the Compose twin of a SwiftUI sheet's inline navigation title with `.cancellationAction` and
 * `.confirmationAction` toolbar items.
 *
 * The title is centered on the sheet, not between the actions: the actions have different widths (and differ per
 * language), so a plain Row would push it off-center. When the title is too long it is ellipsized before it touches
 * an action.
 *
 * [confirmText] `null`: a sheet that acts on tap (a picker) has only the cancel action. [cancelText] is the shared
 * "Cancel" unless a sheet needs another word ("Close").
 */
@Composable
public fun PlazaSheetHeader(
    title: String,
    onCancel: () -> Unit,
    confirmText: String?,
    onConfirm: () -> Unit = {},
    modifier: Modifier = Modifier,
    confirmEnabled: Boolean = true,
    cancelText: String = stringResource(Res.string.plaza_cancel),
) {
    val labelStyle = PlazaTheme.typography.label
    CenteredTitleRow(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = HeaderMinHeight)
            .padding(horizontal = PlazaSpacing.xxs),
        start = {
            TextButton(
                onClick = onCancel,
                colors = ButtonDefaults.textButtonColors(contentColor = PlazaTheme.colors.textPrimary),
            ) { Text(cancelText, style = labelStyle) }
        },
        title = {
            Text(
                text = title,
                style = PlazaTheme.typography.title,
                color = PlazaTheme.colors.textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.semantics { heading() },
            )
        },
        end = {
            if (confirmText == null) {
                // Layout needs a node in every slot.
                Spacer(Modifier)
            } else {
                // The primary action of the sheet: brand color and a heavier weight, like the SwiftUI confirmation item.
                TextButton(
                    onClick = onConfirm,
                    enabled = confirmEnabled,
                    colors = ButtonDefaults.textButtonColors(
                        contentColor = PlazaTheme.colors.brandPrimary,
                        disabledContentColor = PlazaTheme.colors.textSecondary,
                    ),
                ) { Text(confirmText, style = labelStyle.copy(fontWeight = FontWeight.SemiBold)) }
            }
        },
    )
}

/**
 * Three slots in one row; [title] is centered on the whole row. Each side gets as much room as the wider action
 * needs, so the title has the same margin on both sides and never overlaps an action.
 */
@Composable
private fun CenteredTitleRow(
    start: @Composable () -> Unit,
    title: @Composable () -> Unit,
    end: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    Layout(contents = listOf(start, title, end), modifier = modifier) { (startM, titleM, endM), constraints ->
        val loose = constraints.copy(minWidth = 0, minHeight = 0)
        val startP = startM.first().measure(loose)
        val endP = endM.first().measure(loose.copy(maxWidth = max(0, loose.maxWidth - startP.width)))
        val width = constraints.maxWidth
        val side = max(startP.width, endP.width)
        val titleWidth = max(0, width - 2 * side)
        val titleP = titleM.first().measure(Constraints(minWidth = titleWidth, maxWidth = titleWidth))
        val height = maxOf(constraints.minHeight, startP.height, endP.height, titleP.height)
        layout(width, height) {
            startP.placeRelative(0, (height - startP.height) / 2)
            titleP.placeRelative(side, (height - titleP.height) / 2)
            endP.placeRelative(width - endP.width, (height - endP.height) / 2)
        }
    }
}

@Preview
@Composable
private fun PlazaSheetHeaderPreview() {
    PlazaTheme(darkTheme = true) {
        Column {
            PlazaSheetHeader("Add expense", {}, "Save", {})
            PlazaSheetHeader("Add expense", {}, "Save", {}, confirmEnabled = false)
            PlazaSheetHeader("A very long sheet title that does not fit", {}, "OK", {}, cancelText = "Abbrechen")
        }
    }
}

@Preview
@Composable
private fun PlazaSheetHeaderLightPreview() {
    PlazaTheme(darkTheme = false) {
        PlazaSheetHeader("Add expense", {}, "Save", {})
    }
}
