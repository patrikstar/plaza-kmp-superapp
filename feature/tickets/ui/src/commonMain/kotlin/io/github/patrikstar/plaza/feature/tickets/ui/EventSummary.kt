package io.github.patrikstar.plaza.feature.tickets.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCaption
import io.github.patrikstar.plaza.core.designsystem.component.PlazaCard
import io.github.patrikstar.plaza.core.designsystem.component.PlazaLabeledText
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.designsystem.theme.PlazaTheme
import io.github.patrikstar.plaza.core.designsystem.tokens.PlazaSpacing
import io.github.patrikstar.plaza.feature.tickets.presentation.CityUi
import io.github.patrikstar.plaza.feature.tickets.presentation.EventUi
import io.github.patrikstar.plaza.feature.tickets.presentation.FilmShowingUi
import io.github.patrikstar.plaza.feature.tickets.presentation.TrainUi
import io.github.patrikstar.plaza.feature.tickets.presentation.WallTimeUi
import io.github.patrikstar.plaza.feature.tickets.ui.resources.Res
import io.github.patrikstar.plaza.feature.tickets.ui.resources.film_description
import io.github.patrikstar.plaza.feature.tickets.ui.resources.film_hall
import io.github.patrikstar.plaza.feature.tickets.ui.resources.film_time_range
import io.github.patrikstar.plaza.feature.tickets.ui.resources.train_number
import io.github.patrikstar.plaza.feature.tickets.ui.resources.trip_description
import org.jetbrains.compose.resources.stringResource

/** What the tickets are for. One sentence for a screen reader. */
@Composable
internal fun EventSummary(event: EventUi, modifier: Modifier = Modifier) {
    val train = event.train
    val film = event.film
    when {
        train != null -> TrainSummary(event, train, modifier)
        film != null -> FilmSummary(event, film, modifier)
        else -> PlazaLabeledText(timeAndDayText(event.startsAt), event.title, modifier)
    }
}

@Composable
private fun FilmSummary(event: EventUi, film: FilmShowingUi, modifier: Modifier) {
    val title = eventTitle(event)
    val description = stringResource(
        Res.string.film_description,
        title,
        film.hall,
        timeAndDayText(event.startsAt),
        timeText(film.endsAt),
    )
    Column(
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xxs),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            PlazaCaption(PlazaStrings.shortDate(event.startsAt.date))
            PlazaCaption(stringResource(Res.string.film_hall, film.hall))
        }
        Text(title, style = PlazaTheme.typography.title, color = PlazaTheme.colors.textPrimary)
        Text(
            text = stringResource(Res.string.film_time_range, timeText(event.startsAt), timeText(film.endsAt)),
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textPrimary,
        )
    }
}

/** Where from and where to, with the times of the clocks there. */
@Composable
private fun TrainSummary(event: EventUi, train: TrainUi, modifier: Modifier) {
    val description = stringResource(
        Res.string.trip_description,
        cityName(train.from),
        cityName(train.to),
        timeAndDayText(event.startsAt),
        timeAndDayText(train.arrivesAt),
        durationText(train.minutesOnTheWay),
    )
    Column(
        modifier = modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = description },
        verticalArrangement = Arrangement.spacedBy(PlazaSpacing.xxs),
    ) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            PlazaCaption(stringResource(Res.string.train_number, train.number))
            PlazaCaption(durationText(train.minutesOnTheWay))
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(PlazaSpacing.md)) {
            Stop(event.startsAt, train.from, Alignment.Start, Modifier.weight(1f))
            Stop(train.arrivesAt, train.to, Alignment.End, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Stop(time: WallTimeUi, city: CityUi, alignment: Alignment.Horizontal, modifier: Modifier) {
    val textAlign = if (alignment == Alignment.End) TextAlign.End else TextAlign.Start
    Column(modifier, horizontalAlignment = alignment) {
        Text(timeText(time), style = PlazaTheme.typography.title, color = PlazaTheme.colors.textPrimary)
        Text(
            text = cityName(city),
            style = PlazaTheme.typography.body,
            color = PlazaTheme.colors.textPrimary,
            textAlign = textAlign,
        )
        PlazaCaption(PlazaStrings.shortDate(time.date))
    }
}

@Preview
@Composable
private fun EventSummaryPreview() {
    PlazaTheme(darkTheme = true) { PlazaCard { EventSummary(PreviewTickets.nightTrain) } }
}

@Preview
@Composable
private fun FilmSummaryPreview() {
    PlazaTheme(darkTheme = true) { PlazaCard { EventSummary(PreviewTickets.showing) } }
}
