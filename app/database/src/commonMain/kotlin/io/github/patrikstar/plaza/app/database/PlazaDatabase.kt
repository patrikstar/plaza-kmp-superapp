package io.github.patrikstar.plaza.app.database

import androidx.room3.ConstructedBy
import androidx.room3.Database
import androidx.room3.Room
import androidx.room3.RoomDatabase
import androidx.room3.RoomDatabaseConstructor
import androidx.sqlite.SQLiteDriver
import io.github.patrikstar.plaza.core.database.DatabaseDirectory
import io.github.patrikstar.plaza.core.database.buildPlazaDatabase
import io.github.patrikstar.plaza.core.database.databaseBuilder
import io.github.patrikstar.plaza.feature.banking.database.BankingAccountEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingCardEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingDao
import io.github.patrikstar.plaza.feature.banking.database.BankingDemoSeedEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingPaymentEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingRecipientEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingTransactionEntity
import io.github.patrikstar.plaza.feature.banking.database.BankingTransferEntity
import io.github.patrikstar.plaza.feature.budget.database.BudgetDao
import io.github.patrikstar.plaza.feature.budget.database.BudgetEntity
import io.github.patrikstar.plaza.feature.budget.database.CategoryEntity
import io.github.patrikstar.plaza.feature.budget.database.ExpenseEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatContactEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatConversationEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatDao
import io.github.patrikstar.plaza.feature.chat.database.ChatDemoSeedEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatMessageEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatOutboxEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatParticipantEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatReactionEntity
import io.github.patrikstar.plaza.feature.split.database.SplitDao
import io.github.patrikstar.plaza.feature.split.database.SplitDemoSeedEntity
import io.github.patrikstar.plaza.feature.split.database.SplitExpenseEntity
import io.github.patrikstar.plaza.feature.split.database.SplitGroupEntity
import io.github.patrikstar.plaza.feature.split.database.SplitMemberEntity
import io.github.patrikstar.plaza.feature.split.database.SplitParticipantEntity
import io.github.patrikstar.plaza.feature.split.database.SplitSettlementEntity

/**
 * The app's one database file (ADR-027): every mini-app's tables, each prefixed with the feature's name. A feature
 * sees only its own DAO.
 *
 * No migrations while the app is in development: the version stays 1 and a schema change needs the app's data
 * cleared. The first release starts migrations; there is no destructive fallback, so a missing one fails loudly.
 */
@Database(
    entities = [
        BankingAccountEntity::class,
        BankingCardEntity::class,
        BankingTransactionEntity::class,
        BankingTransferEntity::class,
        BankingPaymentEntity::class,
        BankingRecipientEntity::class,
        BankingDemoSeedEntity::class,
        BudgetEntity::class,
        CategoryEntity::class,
        ExpenseEntity::class,
        ChatContactEntity::class,
        ChatConversationEntity::class,
        ChatParticipantEntity::class,
        ChatMessageEntity::class,
        ChatReactionEntity::class,
        ChatOutboxEntity::class,
        ChatDemoSeedEntity::class,
        SplitGroupEntity::class,
        SplitMemberEntity::class,
        SplitExpenseEntity::class,
        SplitParticipantEntity::class,
        SplitSettlementEntity::class,
        SplitDemoSeedEntity::class,
    ],
    version = PlazaDatabase.VERSION,
    exportSchema = true,
)
@ConstructedBy(PlazaDatabaseConstructor::class)
public abstract class PlazaDatabase : RoomDatabase() {
    public abstract fun bankingDao(): BankingDao

    public abstract fun budgetDao(): BudgetDao

    public abstract fun chatDao(): ChatDao

    public abstract fun splitDao(): SplitDao

    public companion object {
        public const val FILE_NAME: String = "plaza.db"
        public const val VERSION: Int = 1
    }
}

/** Room's processor generates the `actual` for every target: the database without reflection. */
@Suppress("KotlinNoActualForExpect")
public expect object PlazaDatabaseConstructor : RoomDatabaseConstructor<PlazaDatabase> {
    override fun initialize(): PlazaDatabase
}

/** Open once for the life of the app (a Koin `single`). */
public fun DatabaseDirectory.plazaDatabase(): PlazaDatabase =
    databaseBuilder(PlazaDatabase.FILE_NAME, PlazaDatabaseConstructor::initialize).buildPlazaDatabase()

/** A fresh database in memory on [driver], for data-layer tests: the queries and constraints are the real ones. */
public fun inMemoryPlazaDatabase(driver: SQLiteDriver): PlazaDatabase =
    Room.inMemoryDatabaseBuilder { PlazaDatabaseConstructor.initialize() }.buildPlazaDatabase(driver)
