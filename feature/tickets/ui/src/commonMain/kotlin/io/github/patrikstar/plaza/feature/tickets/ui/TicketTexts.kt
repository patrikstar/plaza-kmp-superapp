package io.github.patrikstar.plaza.feature.tickets.ui

import androidx.compose.runtime.Composable
import io.github.patrikstar.plaza.core.designsystem.text.PlazaStrings
import io.github.patrikstar.plaza.core.presentation.format.clockTime
import io.github.patrikstar.plaza.feature.tickets.presentation.CityUi
import io.github.patrikstar.plaza.feature.tickets.presentation.EventUi
import io.github.patrikstar.plaza.feature.tickets.presentation.SeatClassUi
import io.github.patrikstar.plaza.feature.tickets.presentation.WallTimeUi
import io.github.patrikstar.plaza.feature.tickets.ui.resources.Res
import io.github.patrikstar.plaza.feature.tickets.ui.resources.city_language
import io.github.patrikstar.plaza.feature.tickets.ui.resources.class_first
import io.github.patrikstar.plaza.feature.tickets.ui.resources.class_lower_berth
import io.github.patrikstar.plaza.feature.tickets.ui.resources.class_other
import io.github.patrikstar.plaza.feature.tickets.ui.resources.class_second
import io.github.patrikstar.plaza.feature.tickets.ui.resources.class_upper_berth
import io.github.patrikstar.plaza.feature.tickets.ui.resources.duration_hours
import io.github.patrikstar.plaza.feature.tickets.ui.resources.duration_hours_minutes
import io.github.patrikstar.plaza.feature.tickets.ui.resources.duration_minutes
import io.github.patrikstar.plaza.feature.tickets.ui.resources.route
import io.github.patrikstar.plaza.feature.tickets.ui.resources.time_and_day
import org.jetbrains.compose.resources.stringResource

/** In the app's language, which the system's locale doesn't tell. */
@Composable
internal fun cityName(city: CityUi): String = city.localNames[stringResource(Res.string.city_language)] ?: city.name

@Composable
internal fun routeText(from: CityUi, to: CityUi): String =
    stringResource(Res.string.route, cityName(from), cityName(to))

/** What the event is called in a list. */
@Composable
internal fun eventTitle(event: EventUi): String = event.train?.let { routeText(it.from, it.to) } ?: event.title

internal fun timeText(time: WallTimeUi): String = clockTime(time.hour, time.minute)

@Composable
internal fun timeAndDayText(time: WallTimeUi): String =
    stringResource(Res.string.time_and_day, timeText(time), PlazaStrings.shortDate(time.date))

@Composable
internal fun durationText(minutes: Int): String {
    val hours = minutes / MINUTES_IN_HOUR
    val rest = minutes % MINUTES_IN_HOUR
    return when {
        hours == 0 -> stringResource(Res.string.duration_minutes, rest)
        rest == 0 -> stringResource(Res.string.duration_hours, hours)
        else -> stringResource(Res.string.duration_hours_minutes, hours, rest)
    }
}

/** "9:41" */
internal fun countdownText(seconds: Int): String =
    "${seconds / SECONDS_IN_MINUTE}:${(seconds % SECONDS_IN_MINUTE).toString().padStart(2, '0')}"

@Composable
internal fun seatClassText(seatClass: SeatClassUi): String = stringResource(
    when (seatClass) {
        SeatClassUi.First -> Res.string.class_first
        SeatClassUi.Second -> Res.string.class_second
        SeatClassUi.LowerBerth -> Res.string.class_lower_berth
        SeatClassUi.UpperBerth -> Res.string.class_upper_berth
        SeatClassUi.Other -> Res.string.class_other
    },
)

private const val MINUTES_IN_HOUR = 60
private const val SECONDS_IN_MINUTE = 60
