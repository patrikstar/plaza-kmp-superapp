package io.github.patrikstar.plaza.feature.tickets.ui

import androidx.compose.runtime.Composable
import androidx.compose.ui.semantics.onClick
import io.github.patrikstar.plaza.core.designsystem.component.PlazaListRow
import io.github.patrikstar.plaza.feature.tickets.presentation.orders.TicketOrderItem
import io.github.patrikstar.plaza.feature.tickets.ui.resources.Res
import io.github.patrikstar.plaza.feature.tickets.ui.resources.orders_open
import io.github.patrikstar.plaza.feature.tickets.ui.resources.orders_refunded
import io.github.patrikstar.plaza.feature.tickets.ui.resources.tickets_count
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/** An order in a list. */
@Composable
internal fun OrderRow(order: TicketOrderItem, onClick: () -> Unit) {
    PlazaListRow(
        title = eventTitle(order.event),
        subtitle = listOfNotNull(
            timeAndDayText(order.event.startsAt),
            pluralStringResource(Res.plurals.tickets_count, order.tickets, order.tickets),
            if (order.isRefunded) stringResource(Res.string.orders_refunded) else null,
        ).joinToString(" · "),
        onClick = onClick,
        onClickLabel = stringResource(Res.string.orders_open),
    )
}
