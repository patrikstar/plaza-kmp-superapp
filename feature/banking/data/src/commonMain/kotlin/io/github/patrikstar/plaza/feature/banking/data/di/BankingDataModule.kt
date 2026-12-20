package io.github.patrikstar.plaza.feature.banking.data.di

import io.github.patrikstar.plaza.core.database.DatabaseTransactions
import io.github.patrikstar.plaza.feature.banking.api.CardPaymentsSource
import io.github.patrikstar.plaza.feature.banking.data.RoomBankingRepository
import io.github.patrikstar.plaza.feature.banking.database.BankingDao
import io.github.patrikstar.plaza.feature.banking.domain.BankingRepository
import io.github.patrikstar.plaza.feature.banking.domain.Today
import kotlin.time.Clock
import kotlin.uuid.Uuid
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn
import org.koin.core.module.Module
import org.koin.dsl.binds
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/**
 * Needs `BankingDao` and `DatabaseTransactions` from the app database (`app:database`, ADR-027). One repository is
 * also Banking's `CardPaymentsSource` for other mini-apps (ADR-029).
 */
public val bankingDataModule: Module = module {
    single<RoomBankingRepository> { create(::roomBankingRepository) } binds
        arrayOf(BankingRepository::class, CardPaymentsSource::class)
    single<Today> { create(::deviceToday) }
}

/** Ids are random UUIDs (ADR-027); the device's time zone is read on every use: it changes when the user travels. */
private fun roomBankingRepository(dao: BankingDao, transactions: DatabaseTransactions): RoomBankingRepository =
    RoomBankingRepository(
        dao = dao,
        transactions = transactions,
        clock = Clock.System,
        timeZone = { TimeZoneContext.System.currentTimeZone() },
        newId = { Uuid.random().toString() },
    )

private fun deviceToday(): Today = Today { Clock.System.todayIn(TimeZoneContext.System.currentTimeZone()) }
