package io.github.patrikstar.plaza.feature.marketplace.ui.order

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.ParcelStepKindUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.ParcelStepUi
import io.github.patrikstar.plaza.feature.marketplace.presentation.order.ParcelUi
import io.github.patrikstar.plaza.feature.marketplace.ui.dayText
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.Res
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.parcel_accepted
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.parcel_collected
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.parcel_in_transit
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.parcel_locker
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.parcel_ready
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.parcel_step_to_come
import io.github.patrikstar.plaza.feature.marketplace.ui.resources.parcel_title
import org.jetbrains.compose.resources.stringResource

/** Where the parcel goes, and how far it is. */
@Composable
internal fun ParcelCard(parcel: ParcelUi, modifier: Modifier = Modifier) {
    PlazaCard(modifier.fillMaxWidth()) {
        SelectionContainer {
            Text(
                stringResource(Res.string.parcel_title, parcel.number),
                style = PlazaTheme.typography.rowTitle,
                modifier = Modifier.semantics { heading() },
            )
        }
        Text(
            stringResource(Res.string.parcel_locker, parcel.lockerId, parcel.city, parcel.address),
            style = PlazaTheme.typography.caption,
            color = PlazaTheme.colors.textSecondary,
            modifier = Modifier.padding(bottom = PlazaSpacing.xs),
        )
        parcel.steps.forEach { Step(it) }
    }
}

@Composable
private fun Step(step: ParcelStepUi) {
    val toCome = stringResource(Res.string.parcel_step_to_come)
    val color = if (step.at == null) PlazaTheme.colors.textSecondary else PlazaTheme.colors.textPrimary
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = PlazaSpacing.xxs)
            // Only the color tells it apart otherwise.
            .semantics(mergeDescendants = true) { if (step.at == null) stateDescription = toCome },
        horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(8.dp).background(
                if (step.at == null) PlazaTheme.colors.borderSubtle else PlazaTheme.colors.brandPrimary,
                CircleShape,
            ),
        )
        Text(stepText(step.kind), style = PlazaTheme.typography.body, color = color, modifier = Modifier.weight(1f))
        step.at?.let {
            Text(
                "${dayText(it.day)}, ${it.time}",
                style = PlazaTheme.typography.caption,
                color = PlazaTheme.colors.textSecondary,
            )
        }
    }
}

@Composable
private fun stepText(kind: ParcelStepKindUi): String = stringResource(
    when (kind) {
        ParcelStepKindUi.Accepted -> Res.string.parcel_accepted
        ParcelStepKindUi.InTransit -> Res.string.parcel_in_transit
        ParcelStepKindUi.Ready -> Res.string.parcel_ready
        ParcelStepKindUi.Collected -> Res.string.parcel_collected
    },
)
