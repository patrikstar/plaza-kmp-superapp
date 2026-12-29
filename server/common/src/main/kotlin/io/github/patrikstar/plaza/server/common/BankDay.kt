package io.github.patrikstar.plaza.server.common

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** The bank's day, wherever the customer is (ADR-055). */
val bankZone: ZoneId = ZoneId.of("Europe/Kyiv")

fun Instant.bankDay(): LocalDate = LocalDate.ofInstant(this, bankZone)

/** The first moment of this day at the bank, in epoch milliseconds. */
fun LocalDate.beginsAt(): Long = atStartOfDay(bankZone).toInstant().toEpochMilli()

/** The other side of what the bank itself gives and takes. */
const val BANK_NAME: String = "Plaza Bank"
