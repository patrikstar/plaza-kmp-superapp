package io.github.patrikstar.plaza.app.database

import androidx.room3.migration.Migration
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.execSQL

/** Every step from one version to the next; a user may come from any of them. */
internal val plazaMigrations: Array<Migration> =
    arrayOf(
        AccountsAndTransfersMigration,
        MarketplaceMigration,
        ContactEmailMigration,
        OrdersMigration,
        ParcelsMigration,
        SubscriptionsMigration,
        CardChargesMigration,
        ClosedCardsMigration,
        BankPaymentsInSplitMigration,
        SplitSyncMigration,
        SplitAccountsMigration,
        SavingsMigration,
        LoansMigration,
        TicketsMigration,
        CinemaTicketsMigration,
    )

/**
 * Banking's tables became those of Accounts and Transfers, and a chat message has a transfer's id (ADR-047). They only
 * repeat what the server has, so they are made anew and the next sync fills them; a message that was still waiting to
 * be sent is lost. Split and Budget exist on this device alone, and aren't touched.
 *
 * The SQL is that of `schemas/…/2.json`, and stays as it is: later versions have their own migrations.
 */
internal object AccountsAndTransfersMigration : Migration(startVersion = 1, endVersion = 2) {
    // Whoever refers to a table goes before it.
    private val replacedTables = listOf(
        "chat_outbox",
        "chat_reaction",
        "chat_message",
        "chat_participant",
        "chat_conversation",
        "chat_contact",
        "banking_transaction",
        "banking_payment",
        "banking_recipient",
        "banking_card",
        "banking_account",
        "banking_sync",
    )

    override suspend fun migrate(connection: SQLiteConnection) {
        replacedTables.forEach { connection.execSQL("DROP TABLE IF EXISTS $it") }
        version2Tables.forEach { connection.execSQL(it.trimIndent()) }
    }
}

/** The marketplace's table is new, and nothing else changes (ADR-050). The SQL is that of `schemas/…/3.json`. */
internal object MarketplaceMigration : Migration(startVersion = 2, endVersion = 3) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS marketplace_listing (
                list TEXT NOT NULL,
                id TEXT NOT NULL,
                title TEXT NOT NULL,
                price_minor INTEGER NOT NULL,
                currency_code TEXT NOT NULL,
                category TEXT NOT NULL,
                condition TEXT NOT NULL,
                city TEXT NOT NULL,
                cover_photo_id TEXT NOT NULL,
                published_at INTEGER NOT NULL,
                PRIMARY KEY(list, id)
            )
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE INDEX IF NOT EXISTS index_marketplace_listing_list_published_at_id
                ON marketplace_listing (list, published_at, id)
            """.trimIndent(),
        )
    }
}

/**
 * A contact may have no email (ADR-050). SQLite can't change a column, so the table is made anew with what it had: messages
 * still waiting to be sent refer to it. Room turns foreign keys on only after the migrations.
 */
internal object ContactEmailMigration : Migration(startVersion = 3, endVersion = 4) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE chat_contact_new (id TEXT NOT NULL, name TEXT NOT NULL, email TEXT, PRIMARY KEY(id))",
        )
        connection.execSQL("INSERT INTO chat_contact_new (id, name, email) SELECT id, name, email FROM chat_contact")
        connection.execSQL("DROP TABLE chat_contact")
        connection.execSQL("ALTER TABLE chat_contact_new RENAME TO chat_contact")
    }
}

/** The marketplace knows orders, and whether a listing is still for sale (ADR-050). The SQL is that of `schemas/…/5.json`. */
internal object OrdersMigration : Migration(startVersion = 4, endVersion = 5) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE marketplace_listing ADD COLUMN status TEXT NOT NULL DEFAULT 'active'")
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS marketplace_order (
                id TEXT NOT NULL,
                listing_id TEXT NOT NULL,
                title TEXT NOT NULL,
                cover_photo_id TEXT,
                price_minor INTEGER NOT NULL,
                currency_code TEXT NOT NULL,
                is_mine_to_sell INTEGER NOT NULL,
                person_id TEXT NOT NULL,
                person_name TEXT NOT NULL,
                status TEXT NOT NULL,
                created_at INTEGER NOT NULL,
                deadline INTEGER,
                ended_by TEXT,
                PRIMARY KEY(id)
            )
            """.trimIndent(),
        )
    }
}

/** Purchases can be sent as parcels (ADR-051). */
internal object ParcelsMigration : Migration(startVersion = 5, endVersion = 6) {
    private val texts = listOf("number", "status", "locker_id", "city", "address")
    private val times = listOf("accepted_at", "sent_at", "ready_at", "collected_at", "collect_by")

    override suspend fun migrate(connection: SQLiteConnection) {
        (texts.map { "$it TEXT" } + times.map { "$it INTEGER" }).forEach { column ->
            connection.execSQL("ALTER TABLE marketplace_order ADD COLUMN parcel_$column")
        }
    }
}

/** Subscriptions are new, and nothing else changes (ADR-052). The SQL is that of `schemas/…/7.json`. */
internal object SubscriptionsMigration : Migration(startVersion = 6, endVersion = 7) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS subscriptions_subscription (
                id TEXT NOT NULL,
                name TEXT NOT NULL,
                amount_minor INTEGER NOT NULL,
                currency_code TEXT NOT NULL,
                period TEXT NOT NULL,
                first_on TEXT NOT NULL,
                category TEXT NOT NULL,
                service_id TEXT,
                PRIMARY KEY(id)
            )
            """.trimIndent(),
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS subscriptions_service (
                id TEXT NOT NULL,
                name TEXT NOT NULL,
                category TEXT NOT NULL,
                color TEXT NOT NULL,
                PRIMARY KEY(id)
            )
            """.trimIndent(),
        )
    }
}

/** Subscriptions can be paid from a card (ADR-052). The next refresh fills the new columns. */
internal object CardChargesMigration : Migration(startVersion = 7, endVersion = 8) {
    override suspend fun migrate(connection: SQLiteConnection) {
        listOf("card_id", "charge_due_on", "charge_status", "charge_problem").forEach { column ->
            connection.execSQL("ALTER TABLE subscriptions_subscription ADD COLUMN $column TEXT")
        }
    }
}

/** A card can be closed on its own (ADR-046 Amendment 1). */
internal object ClosedCardsMigration : Migration(startVersion = 8, endVersion = 9) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE accounts_card ADD COLUMN closed_at INTEGER")
    }
}

/** An expense knows the bank payment it was made from; those that are there were typed in (ADR-054). */
internal object BankPaymentsInSplitMigration : Migration(startVersion = 9, endVersion = 10) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE split_expense ADD COLUMN bank_payment_id TEXT")
        connection.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS index_split_expense_bank_payment_id ON split_expense (bank_payment_id)",
        )
    }
}

/**
 * Split's groups go to the server (ADR-053). I get an id of my own in each group instead of `me`, and everything that is on
 * this device waits to be sent, as if it had just been made. Room turns foreign keys on only after the migrations.
 */
internal object SplitSyncMigration : Migration(startVersion = 10, endVersion = 11) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE split_group ADD COLUMN synced_version INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE split_settlement ADD COLUMN is_bank_payment INTEGER NOT NULL DEFAULT 0")
        connection.execSQL(
            "UPDATE split_settlement SET is_bank_payment = 1 WHERE id IN (SELECT id FROM transfers_payment)",
        )
        giveMeIds(connection)
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS split_outbox (
                position INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                group_id TEXT NOT NULL,
                kind TEXT NOT NULL,
                item_id TEXT NOT NULL,
                change_id TEXT,
                FOREIGN KEY(group_id) REFERENCES split_group(id) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """.trimIndent(),
        )
        connection.execSQL("CREATE INDEX IF NOT EXISTS index_split_outbox_group_id ON split_outbox (group_id)")
        enqueueEverything(connection)
    }

    private fun giveMeIds(connection: SQLiteConnection) {
        connection.execSQL(
            "CREATE TABLE split_my_id AS SELECT group_id, $RANDOM_UUID AS id FROM split_member WHERE id = 'me'",
        )
        connection.execSQL(
            """
            UPDATE split_expense_participant SET member_id = (
                SELECT mine.id FROM split_my_id mine JOIN split_expense e ON e.group_id = mine.group_id
                WHERE e.id = split_expense_participant.expense_id
            ) WHERE member_id = 'me'
            """.trimIndent(),
        )
        listOf(
            "split_expense" to "paid_by",
            "split_settlement" to "from_member_id",
            "split_settlement" to "to_member_id",
            "split_member" to "id",
        ).forEach { (table, column) ->
            connection.execSQL(
                "UPDATE $table SET $column = (SELECT id FROM split_my_id WHERE group_id = $table.group_id) " +
                    "WHERE $column = 'me'",
            )
        }
        connection.execSQL("DROP TABLE split_my_id")
    }

    /** The server refuses an expense of somebody it doesn't know, and a removed member can't be added as one. */
    private fun enqueueEverything(connection: SQLiteConnection) {
        listOf(
            "SELECT id, 'group', id, NULL FROM split_group ORDER BY position",
            "SELECT group_id, 'member', id, NULL FROM split_member WHERE is_me = 0 ORDER BY group_id, position",
            "SELECT group_id, 'expense', id, $RANDOM_UUID FROM split_expense ORDER BY group_id, position",
            "SELECT group_id, 'settlement', id, NULL FROM split_settlement ORDER BY group_id, position",
            "SELECT group_id, 'member_removal', id, NULL FROM split_member WHERE is_removed = 1",
        ).forEach { connection.execSQL("INSERT INTO split_outbox (group_id, kind, item_id, change_id) $it") }
    }

    /** Another one for each row. */
    private const val RANDOM_UUID =
        "lower(hex(randomblob(4)) || '-' || hex(randomblob(2)) || '-4' || substr(hex(randomblob(2)), 2) || '-a' || " +
            "substr(hex(randomblob(2)), 2) || '-' || hex(randomblob(6)))"
}

/**
 * Split knows who has an account and who changed an expense (ADR-053). Until now everybody was alone in their groups. The next
 * sync asks for all of them again: the server had more to say than there was room for.
 */
internal object SplitAccountsMigration : Migration(startVersion = 11, endVersion = 12) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE split_member ADD COLUMN has_account INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE split_member ADD COLUMN is_owner INTEGER NOT NULL DEFAULT 0")
        connection.execSQL("ALTER TABLE split_member ADD COLUMN invited_by TEXT")
        connection.execSQL("ALTER TABLE split_expense ADD COLUMN changed_by TEXT")
        connection.execSQL("UPDATE split_member SET has_account = 1, is_owner = 1 WHERE is_me = 1")
        connection.execSQL("UPDATE split_group SET synced_version = 0")
    }
}

/**
 * There are savings (ADR-055); every account that is here is a current one. The next sync asks for everything again: until now the
 * app left out accounts of a kind it didn't know.
 */
internal object SavingsMigration : Migration(startVersion = 12, endVersion = 13) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE accounts_account ADD COLUMN kind TEXT NOT NULL DEFAULT 'current'")
        connection.execSQL("ALTER TABLE accounts_account ADD COLUMN rate_basis_points INTEGER")
        connection.execSQL("UPDATE accounts_sync SET version = 0")
    }
}

/** There are loans (ADR-055). The next sync fills their tables. */
internal object LoansMigration : Migration(startVersion = 13, endVersion = 14) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS loans_loan (
                id TEXT NOT NULL,
                currency_code TEXT NOT NULL,
                amount_minor INTEGER NOT NULL,
                months INTEGER NOT NULL,
                rate_basis_points INTEGER NOT NULL,
                started_on TEXT NOT NULL,
                status TEXT NOT NULL,
                owed_minor INTEGER NOT NULL,
                payoff_minor INTEGER NOT NULL,
                repaid_on TEXT,
                PRIMARY KEY(id)
            )
            """,
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS loans_payment (
                loan_id TEXT NOT NULL,
                number INTEGER NOT NULL,
                due_on TEXT NOT NULL,
                amount_minor INTEGER NOT NULL,
                status TEXT NOT NULL,
                paid_on TEXT,
                PRIMARY KEY(loan_id, number),
                FOREIGN KEY(loan_id) REFERENCES loans_loan(id) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """,
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS loans_application (
                id TEXT NOT NULL,
                currency_code TEXT NOT NULL,
                amount_minor INTEGER NOT NULL,
                months INTEGER NOT NULL,
                rate_basis_points INTEGER NOT NULL,
                status TEXT NOT NULL,
                sent_at INTEGER NOT NULL,
                rejection TEXT,
                offer_minor INTEGER,
                offer_ends_at INTEGER,
                PRIMARY KEY(id)
            )
            """,
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS loans_terms (
                currency_code TEXT NOT NULL,
                position INTEGER NOT NULL,
                rate_basis_points INTEGER NOT NULL,
                min_minor INTEGER NOT NULL,
                max_minor INTEGER NOT NULL,
                PRIMARY KEY(currency_code)
            )
            """,
        )
    }
}

/** There are tickets (ADR-056). The next sync fills their tables. */
internal object TicketsMigration : Migration(startVersion = 14, endVersion = 15) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS tickets_city (
                id TEXT NOT NULL,
                name TEXT NOT NULL,
                local_names TEXT NOT NULL,
                time_zone TEXT NOT NULL,
                PRIMARY KEY(id)
            )
            """,
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS tickets_order (
                id TEXT NOT NULL,
                status TEXT NOT NULL,
                event_id TEXT NOT NULL,
                title TEXT NOT NULL,
                starts_at INTEGER NOT NULL,
                time_zone TEXT NOT NULL,
                plan_id TEXT NOT NULL,
                total_minor INTEGER NOT NULL,
                currency_code TEXT NOT NULL,
                train_number TEXT,
                train_from_city TEXT,
                train_to_city TEXT,
                train_arrives_at INTEGER,
                PRIMARY KEY(id)
            )
            """,
        )
        connection.execSQL(
            """
            CREATE TABLE IF NOT EXISTS tickets_ticket (
                order_id TEXT NOT NULL,
                seat_id TEXT NOT NULL,
                position INTEGER NOT NULL,
                section TEXT NOT NULL,
                number TEXT NOT NULL,
                seat_class TEXT NOT NULL,
                price_minor INTEGER NOT NULL,
                code TEXT,
                PRIMARY KEY(order_id, seat_id),
                FOREIGN KEY(order_id) REFERENCES tickets_order(id) ON UPDATE NO ACTION ON DELETE CASCADE
            )
            """,
        )
    }
}

/** A ticket can be for a film, with a row besides the seat (ADR-056, Amendment 1). Those for trains stay. */
internal object CinemaTicketsMigration : Migration(startVersion = 15, endVersion = 16) {
    override suspend fun migrate(connection: SQLiteConnection) {
        connection.execSQL("ALTER TABLE tickets_order ADD COLUMN film_id TEXT")
        connection.execSQL("ALTER TABLE tickets_order ADD COLUMN film_local_titles TEXT")
        connection.execSQL("ALTER TABLE tickets_order ADD COLUMN film_hall TEXT")
        connection.execSQL("ALTER TABLE tickets_order ADD COLUMN film_ends_at INTEGER")
        connection.execSQL("ALTER TABLE tickets_ticket ADD COLUMN seat_row TEXT")
    }
}

private val version2Tables = listOf(
    """
    CREATE TABLE IF NOT EXISTS accounts_account (
        id TEXT NOT NULL,
        name TEXT NOT NULL,
        iban TEXT NOT NULL,
        currency_code TEXT NOT NULL,
        currency_fraction_digits INTEGER NOT NULL,
        balance_minor INTEGER NOT NULL,
        closed_at INTEGER,
        position INTEGER NOT NULL,
        PRIMARY KEY(id)
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS accounts_card (
        id TEXT NOT NULL,
        account_id TEXT NOT NULL,
        network TEXT NOT NULL,
        number TEXT NOT NULL,
        expiry_month INTEGER NOT NULL,
        expiry_year INTEGER NOT NULL,
        cvv TEXT NOT NULL,
        holder TEXT NOT NULL,
        is_frozen INTEGER NOT NULL,
        name TEXT,
        position INTEGER NOT NULL,
        PRIMARY KEY(id),
        FOREIGN KEY(account_id) REFERENCES accounts_account(id) ON UPDATE NO ACTION ON DELETE RESTRICT
    )
    """,
    "CREATE INDEX IF NOT EXISTS index_accounts_card_account_id ON accounts_card (account_id)",
    """
    CREATE TABLE IF NOT EXISTS accounts_transaction (
        id TEXT NOT NULL,
        account_id TEXT NOT NULL,
        amount_minor INTEGER NOT NULL,
        kind TEXT NOT NULL,
        title TEXT NOT NULL,
        search_text TEXT NOT NULL,
        category_key TEXT,
        card_id TEXT,
        occurred_at INTEGER NOT NULL,
        payment_id TEXT,
        status TEXT,
        PRIMARY KEY(id),
        FOREIGN KEY(account_id) REFERENCES accounts_account(id) ON UPDATE NO ACTION ON DELETE RESTRICT,
        FOREIGN KEY(card_id) REFERENCES accounts_card(id) ON UPDATE NO ACTION ON DELETE RESTRICT
    )
    """,
    """
    CREATE INDEX IF NOT EXISTS index_accounts_transaction_account_id_occurred_at_id
        ON accounts_transaction (account_id, occurred_at, id)
    """,
    "CREATE INDEX IF NOT EXISTS index_accounts_transaction_card_id ON accounts_transaction (card_id)",
    """
    CREATE INDEX IF NOT EXISTS index_accounts_transaction_kind_occurred_at
        ON accounts_transaction (kind, occurred_at)
    """,
    """
    CREATE TABLE IF NOT EXISTS accounts_sync (
        version INTEGER NOT NULL,
        id INTEGER NOT NULL,
        PRIMARY KEY(id)
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS transfers_payment (
        id TEXT NOT NULL,
        account_id TEXT NOT NULL,
        recipient_name TEXT NOT NULL,
        account_kind TEXT NOT NULL,
        account_value TEXT NOT NULL,
        amount_minor INTEGER NOT NULL,
        currency_code TEXT NOT NULL,
        status TEXT NOT NULL,
        rejection TEXT,
        purpose TEXT,
        reference TEXT,
        sent_at INTEGER NOT NULL,
        settled_at INTEGER,
        needs_delivery INTEGER NOT NULL,
        PRIMARY KEY(id)
    )
    """,
    "CREATE INDEX IF NOT EXISTS index_transfers_payment_needs_delivery ON transfers_payment (needs_delivery)",
    """
    CREATE TABLE IF NOT EXISTS transfers_person_transfer (
        id TEXT NOT NULL,
        kind TEXT NOT NULL,
        payer_id TEXT NOT NULL,
        receiver_id TEXT NOT NULL,
        amount_minor INTEGER NOT NULL,
        currency_code TEXT NOT NULL,
        status TEXT NOT NULL,
        PRIMARY KEY(id)
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS transfers_recipient (
        id TEXT NOT NULL,
        name TEXT NOT NULL,
        account_kind TEXT NOT NULL,
        account_value TEXT NOT NULL,
        last_used_at INTEGER NOT NULL,
        PRIMARY KEY(id)
    )
    """,
    """
    CREATE UNIQUE INDEX IF NOT EXISTS index_transfers_recipient_account_kind_account_value
        ON transfers_recipient (account_kind, account_value)
    """,
    "CREATE INDEX IF NOT EXISTS index_transfers_recipient_last_used_at ON transfers_recipient (last_used_at)",
    """
    CREATE TABLE IF NOT EXISTS transfers_sync (
        version INTEGER NOT NULL,
        id INTEGER NOT NULL,
        PRIMARY KEY(id)
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS chat_contact (
        id TEXT NOT NULL,
        name TEXT NOT NULL,
        email TEXT NOT NULL,
        PRIMARY KEY(id)
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS chat_conversation (
        id TEXT NOT NULL,
        group_title TEXT,
        contact_id TEXT,
        synced_version INTEGER NOT NULL,
        PRIMARY KEY(id),
        FOREIGN KEY(contact_id) REFERENCES chat_contact(id) ON UPDATE NO ACTION ON DELETE NO ACTION
    )
    """,
    "CREATE INDEX IF NOT EXISTS index_chat_conversation_contact_id ON chat_conversation (contact_id)",
    """
    CREATE TABLE IF NOT EXISTS chat_participant (
        conversation_id TEXT NOT NULL,
        contact_id TEXT NOT NULL,
        is_removed INTEGER NOT NULL,
        PRIMARY KEY(conversation_id, contact_id),
        FOREIGN KEY(conversation_id) REFERENCES chat_conversation(id) ON UPDATE NO ACTION ON DELETE CASCADE,
        FOREIGN KEY(contact_id) REFERENCES chat_contact(id) ON UPDATE NO ACTION ON DELETE NO ACTION
    )
    """,
    "CREATE INDEX IF NOT EXISTS index_chat_participant_contact_id ON chat_participant (contact_id)",
    """
    CREATE TABLE IF NOT EXISTS chat_message (
        id TEXT NOT NULL,
        conversation_id TEXT NOT NULL,
        sender_id TEXT,
        text TEXT NOT NULL,
        sent_at INTEGER NOT NULL,
        status TEXT,
        is_unread INTEGER NOT NULL,
        reply_to_id TEXT,
        is_edited INTEGER NOT NULL,
        is_deleted INTEGER NOT NULL,
        transfer_id TEXT,
        PRIMARY KEY(id),
        FOREIGN KEY(conversation_id) REFERENCES chat_conversation(id) ON UPDATE NO ACTION ON DELETE CASCADE,
        FOREIGN KEY(sender_id) REFERENCES chat_contact(id) ON UPDATE NO ACTION ON DELETE NO ACTION
    )
    """,
    """
    CREATE INDEX IF NOT EXISTS index_chat_message_conversation_id_sent_at_id
        ON chat_message (conversation_id, sent_at, id)
    """,
    "CREATE INDEX IF NOT EXISTS index_chat_message_sender_id ON chat_message (sender_id)",
    """
    CREATE TABLE IF NOT EXISTS chat_reaction (
        message_id TEXT NOT NULL,
        reactor_id TEXT NOT NULL,
        emoji TEXT NOT NULL,
        PRIMARY KEY(message_id, reactor_id),
        FOREIGN KEY(message_id) REFERENCES chat_message(id) ON UPDATE NO ACTION ON DELETE CASCADE
    )
    """,
    """
    CREATE TABLE IF NOT EXISTS chat_outbox (
        position INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
        message_id TEXT NOT NULL,
        kind TEXT NOT NULL,
        FOREIGN KEY(message_id) REFERENCES chat_message(id) ON UPDATE NO ACTION ON DELETE CASCADE
    )
    """,
    "CREATE INDEX IF NOT EXISTS index_chat_outbox_message_id ON chat_outbox (message_id)",
)
