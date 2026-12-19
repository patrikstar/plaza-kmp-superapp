package io.github.patrikstar.plaza.feature.budget.data

import io.github.patrikstar.plaza.feature.budget.database.BudgetDatabase

/** A fresh database in memory, on a real SQLite: the queries, constraints and Flows under test are Room's own. */
internal expect fun inMemoryBudgetDatabase(): BudgetDatabase
