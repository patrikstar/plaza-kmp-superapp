package io.github.patrikstar.plaza.feature.budget.data

import androidx.room3.Room
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.github.patrikstar.plaza.feature.budget.database.BudgetDatabase
import io.github.patrikstar.plaza.feature.budget.database.BudgetDatabaseConstructor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO

internal actual fun inMemoryBudgetDatabase(): BudgetDatabase =
    Room.inMemoryDatabaseBuilder { BudgetDatabaseConstructor.initialize() }
        .setDriver(BundledSQLiteDriver())
        .setQueryCoroutineContext(Dispatchers.IO)
        .build()
