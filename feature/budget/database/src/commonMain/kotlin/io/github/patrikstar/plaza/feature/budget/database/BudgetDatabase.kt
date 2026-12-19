package io.github.patrikstar.plaza.feature.budget.database

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import io.github.patrikstar.plaza.core.database.DatabaseDirectory
import io.github.patrikstar.plaza.core.database.buildPlazaDatabase
import io.github.patrikstar.plaza.core.database.databaseBuilder

/**
 * The Budget mini-app's own database file (ADR-026): mini-apps don't share tables, so each can change its schema
 * alone. A new version needs a migration and its exported schema in `schemas/`.
 */
@Database(
    entities = [BudgetEntity::class, CategoryEntity::class, ExpenseEntity::class],
    version = 1,
    exportSchema = true,
)
@ConstructedBy(BudgetDatabaseConstructor::class)
public abstract class BudgetDatabase : RoomDatabase() {
    public abstract fun budgetDao(): BudgetDao

    public companion object {
        public const val FILE_NAME: String = "budget.db"
    }
}

/** Room's processor generates the `actual` for every target: the database without reflection. */
@Suppress("KotlinNoActualForExpect")
public expect object BudgetDatabaseConstructor : RoomDatabaseConstructor<BudgetDatabase> {
    override fun initialize(): BudgetDatabase
}

/** Open once for the life of the app (a Koin `single`). */
public fun DatabaseDirectory.budgetDatabase(): BudgetDatabase =
    databaseBuilder(BudgetDatabase.FILE_NAME, BudgetDatabaseConstructor::initialize).buildPlazaDatabase()
