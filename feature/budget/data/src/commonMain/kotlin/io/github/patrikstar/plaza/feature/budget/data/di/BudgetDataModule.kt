package io.github.patrikstar.plaza.feature.budget.data.di

import io.github.patrikstar.plaza.feature.budget.data.RoomBudgetRepository
import io.github.patrikstar.plaza.feature.budget.database.BudgetDao
import io.github.patrikstar.plaza.feature.budget.domain.BudgetRepository
import io.github.patrikstar.plaza.feature.settings.api.AppSettingsSource
import org.koin.core.module.Module
import org.koin.dsl.module
import org.koin.plugin.module.dsl.create

/** Needs `BudgetDao` from the app database (`app:database`, ADR-027) and `AppSettingsSource` from Settings. */
public val budgetDataModule: Module = module {
    single<BudgetRepository> { create(::roomBudgetRepository) }
}

private fun roomBudgetRepository(dao: BudgetDao, settings: AppSettingsSource): BudgetRepository =
    RoomBudgetRepository(dao, settings)
