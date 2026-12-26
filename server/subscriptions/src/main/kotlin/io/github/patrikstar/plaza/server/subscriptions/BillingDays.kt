package io.github.patrikstar.plaza.server.subscriptions

import io.github.patrikstar.plaza.feature.subscriptions.contract.BillingSchedule
import java.time.Instant
import kotlinx.datetime.LocalDate
import kotlinx.datetime.toJavaLocalDate
import kotlinx.datetime.toKotlinLocalDate

/** The day it is for the user at [instant]. */
internal fun SubscriptionDetails.dayAt(instant: Instant): LocalDate =
    instant.atZone(timeZone).toLocalDate().toKotlinLocalDate()

/** The payment day on [from] or after it. */
internal fun SubscriptionDetails.nextOn(from: LocalDate): LocalDate =
    checkNotNull(BillingSchedule.nextOn(firstOn, period, from)) { "Validated: $period" }

/** Epoch milliseconds. Not always midnight: some days begin an hour later. */
internal fun SubscriptionDetails.dayBegins(day: LocalDate): Long =
    day.toJavaLocalDate().atStartOfDay(timeZone).toInstant().toEpochMilli()

/** Paid on the same days with the same card. */
internal fun SubscriptionDetails.hasSameDaysAs(other: SubscriptionDetails): Boolean =
    cardId == other.cardId && firstOn == other.firstOn && period == other.period && timeZone == other.timeZone
