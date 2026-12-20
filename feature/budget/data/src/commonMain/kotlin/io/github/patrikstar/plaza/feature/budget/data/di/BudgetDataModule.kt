package io.github.patrikstar.plaza.feature.budget.data.di

import io.github.patrikstar.plaza.feature.budget.data.RoomBudgetRepository
import io.github.patrikstar.plaza.feature.budget.database.BudgetDao
import io.github.patrikstar.plaza.feature.budget.domain.BudgetRepository
import io.github.patrikstar.plaza.feature.budget.domain.Today
import io.github.patrikstar.plaza.feature.settings.api.AppSettingsSource
import kotlin.time.Clock
import kotlinx.datetime.TimeZoneContext
import kotlinx.datetime.todayIn
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/** Needs `BudgetDao` from the app database (`app:database`, ADR-027) and `AppSettingsSource` from Settings. */
public val budgetDataModule: Module = module {
    single<BudgetRepository> { create(::roomBudgetRepository) }
    single<Today> { create(::deviceToday) }
}

private fun roomBudgetRepository(dao: BudgetDao, settings: AppSettingsSource): BudgetRepository =
    RoomBudgetRepository(dao, settings)

/** The device's time zone, read on every call: it changes when the user travels. */
private fun deviceToday(): Today = Today { Clock.System.todayIn(TimeZoneContext.System.currentTimeZone()) }
