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
import io.github.patrikstar.plaza.feature.accounts.database.AccountEntity
import io.github.patrikstar.plaza.feature.accounts.database.AccountsDao
import io.github.patrikstar.plaza.feature.accounts.database.AccountsSyncEntity
import io.github.patrikstar.plaza.feature.accounts.database.CardEntity
import io.github.patrikstar.plaza.feature.accounts.database.TransactionEntity
import io.github.patrikstar.plaza.feature.budget.database.BudgetDao
import io.github.patrikstar.plaza.feature.budget.database.BudgetEntity
import io.github.patrikstar.plaza.feature.budget.database.CategoryEntity
import io.github.patrikstar.plaza.feature.budget.database.ExpenseEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatContactEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatConversationEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatDao
import io.github.patrikstar.plaza.feature.chat.database.ChatMessageEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatOutboxEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatParticipantEntity
import io.github.patrikstar.plaza.feature.chat.database.ChatReactionEntity
import io.github.patrikstar.plaza.feature.loans.database.LoanApplicationEntity
import io.github.patrikstar.plaza.feature.loans.database.LoanEntity
import io.github.patrikstar.plaza.feature.loans.database.LoanPaymentEntity
import io.github.patrikstar.plaza.feature.loans.database.LoanTermsEntity
import io.github.patrikstar.plaza.feature.loans.database.LoansDao
import io.github.patrikstar.plaza.feature.marketplace.database.ListingEntity
import io.github.patrikstar.plaza.feature.marketplace.database.MarketplaceDao
import io.github.patrikstar.plaza.feature.marketplace.database.OrderEntity
import io.github.patrikstar.plaza.feature.split.database.SplitDao
import io.github.patrikstar.plaza.feature.split.database.SplitExpenseEntity
import io.github.patrikstar.plaza.feature.split.database.SplitGroupEntity
import io.github.patrikstar.plaza.feature.split.database.SplitMemberEntity
import io.github.patrikstar.plaza.feature.split.database.SplitOutboxEntity
import io.github.patrikstar.plaza.feature.split.database.SplitParticipantEntity
import io.github.patrikstar.plaza.feature.split.database.SplitSettlementEntity
import io.github.patrikstar.plaza.feature.subscriptions.database.ServiceEntity
import io.github.patrikstar.plaza.feature.subscriptions.database.SubscriptionEntity
import io.github.patrikstar.plaza.feature.subscriptions.database.SubscriptionsDao
import io.github.patrikstar.plaza.feature.tickets.database.CityEntity
import io.github.patrikstar.plaza.feature.tickets.database.TicketEntity
import io.github.patrikstar.plaza.feature.tickets.database.TicketOrderEntity
import io.github.patrikstar.plaza.feature.tickets.database.TicketsDao
import io.github.patrikstar.plaza.feature.transfers.database.PaymentEntity
import io.github.patrikstar.plaza.feature.transfers.database.PersonTransferEntity
import io.github.patrikstar.plaza.feature.transfers.database.RecipientEntity
import io.github.patrikstar.plaza.feature.transfers.database.TransfersDao
import io.github.patrikstar.plaza.feature.transfers.database.TransfersSyncEntity

/**
 * The app's one database file (ADR-027): every mini-app's tables, each prefixed with the feature's name. A feature
 * sees only its own DAO.
 *
 * A schema change is a new version with its migration in [plazaMigrations]; there is no destructive fallback, so a missing
 * one fails loudly.
 */
@Database(
    entities = [
        AccountEntity::class,
        CardEntity::class,
        TransactionEntity::class,
        AccountsSyncEntity::class,
        BudgetEntity::class,
        CategoryEntity::class,
        ExpenseEntity::class,
        ChatContactEntity::class,
        ChatConversationEntity::class,
        ChatParticipantEntity::class,
        ChatMessageEntity::class,
        ChatReactionEntity::class,
        ChatOutboxEntity::class,
        LoanEntity::class,
        LoanPaymentEntity::class,
        LoanApplicationEntity::class,
        LoanTermsEntity::class,
        ListingEntity::class,
        OrderEntity::class,
        SplitGroupEntity::class,
        SplitMemberEntity::class,
        SplitExpenseEntity::class,
        SplitParticipantEntity::class,
        SplitSettlementEntity::class,
        SplitOutboxEntity::class,
        SubscriptionEntity::class,
        ServiceEntity::class,
        CityEntity::class,
        TicketOrderEntity::class,
        TicketEntity::class,
        PaymentEntity::class,
        PersonTransferEntity::class,
        RecipientEntity::class,
        TransfersSyncEntity::class,
    ],
    version = PlazaDatabase.VERSION,
    exportSchema = true,
)
@ConstructedBy(PlazaDatabaseConstructor::class)
public abstract class PlazaDatabase : RoomDatabase() {
    public abstract fun accountsDao(): AccountsDao

    public abstract fun budgetDao(): BudgetDao

    public abstract fun chatDao(): ChatDao

    public abstract fun loansDao(): LoansDao

    public abstract fun marketplaceDao(): MarketplaceDao

    public abstract fun splitDao(): SplitDao

    public abstract fun subscriptionsDao(): SubscriptionsDao

    public abstract fun ticketsDao(): TicketsDao

    public abstract fun transfersDao(): TransfersDao

    public companion object {
        public const val FILE_NAME: String = "plaza.db"
        public const val VERSION: Int = 16
    }
}

/** Room's processor generates the `actual` for every target: the database without reflection. */
@Suppress("KotlinNoActualForExpect")
public expect object PlazaDatabaseConstructor : RoomDatabaseConstructor<PlazaDatabase> {
    override fun initialize(): PlazaDatabase
}

/** Open once for the life of the app (a Koin `single`). */
public fun DatabaseDirectory.plazaDatabase(): PlazaDatabase =
    databaseBuilder(PlazaDatabase.FILE_NAME, PlazaDatabaseConstructor::initialize)
        .addMigrations(*plazaMigrations)
        .buildPlazaDatabase()

/** A fresh database in memory on [driver], for data-layer tests: the queries and constraints are the real ones. */
public fun inMemoryPlazaDatabase(driver: SQLiteDriver): PlazaDatabase =
    Room.inMemoryDatabaseBuilder { PlazaDatabaseConstructor.initialize() }.buildPlazaDatabase(driver)
