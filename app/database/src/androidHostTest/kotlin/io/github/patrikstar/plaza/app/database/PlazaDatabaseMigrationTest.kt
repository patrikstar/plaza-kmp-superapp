package io.github.patrikstar.plaza.app.database

import androidx.room3.Room
import androidx.room3.useReaderConnection
import androidx.sqlite.SQLiteConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import androidx.sqlite.execSQL
import io.github.patrikstar.plaza.core.database.buildPlazaDatabase
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.uuid.Uuid
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Opens a file an older app version left behind. Room itself compares every table with the current schema after that. */
class PlazaDatabaseMigrationTest {

    private val directory = createTempDirectory("plaza-db").toFile()
    private val file = File(directory, PlazaDatabase.FILE_NAME)

    @AfterTest
    fun delete() {
        directory.deleteRecursively()
    }

    @Test
    fun version1KeepsWhatOnlyThisDeviceHas() = runTest {
        createDatabase(version = 1) {
            execSQL(
                "INSERT INTO split_group (id, name, currency_code, currency_fraction_digits, position) " +
                    "VALUES ('trip', 'Lviv', 'UAH', 2, 0)",
            )
            execSQL("INSERT INTO budget (id, currency_code, currency_fraction_digits) VALUES (1, 'EUR', 2)")
            execSQL("INSERT INTO chat_contact (id, name, email) VALUES ('danylo', 'Danylo', 'danylo@example.com')")
        }

        assertEquals(listOf("trip"), query("SELECT id FROM split_group"))
        assertEquals(listOf("EUR"), query("SELECT currency_code FROM budget"))
        assertEquals(emptyList(), query("SELECT id FROM chat_contact"))
        assertEquals(emptyList(), query("SELECT name FROM sqlite_master WHERE name LIKE 'banking%'"))
    }

    @Test
    fun version2KeepsEverythingAndGetsTheMarketplace() = runTest {
        createDatabase(version = 2) {
            execSQL("INSERT INTO chat_contact (id, name, email) VALUES ('danylo', 'Danylo', 'danylo@example.com')")
        }

        assertEquals(listOf("danylo"), query("SELECT id FROM chat_contact"))
        assertEquals(emptyList(), query("SELECT id FROM marketplace_listing"))
    }

    @Test
    fun version3KeepsTheChatsWithTheirContacts() = runTest {
        createDatabase(version = 3) {
            execSQL("INSERT INTO chat_contact (id, name, email) VALUES ('danylo', 'Danylo', 'danylo@example.com')")
            execSQL("INSERT INTO chat_conversation (id, contact_id, synced_version) VALUES ('chat', 'danylo', 1)")
            execSQL(
                "INSERT INTO chat_message " +
                    "(id, conversation_id, sender_id, text, sent_at, is_unread, is_edited, is_deleted) " +
                    "VALUES ('hi', 'chat', 'danylo', 'Hi', 1, 0, 0, 0)",
            )
        }

        assertEquals(listOf("danylo@example.com"), query("SELECT email FROM chat_contact"))
        assertEquals(
            listOf("Danylo"),
            query("SELECT c.name FROM chat_message m JOIN chat_contact c ON c.id = m.sender_id"),
        )
        assertEquals(
            listOf("chat_contact"),
            query("SELECT DISTINCT \"table\" FROM pragma_foreign_key_list('chat_conversation')"),
        )
        assertEquals(emptyList(), query("SELECT \"table\" FROM pragma_foreign_key_check"))
    }

    @Test
    fun version4KeepsTheListingsAsForSaleAndGetsOrders() = runTest {
        createDatabase(version = 4) {
            execSQL(
                "INSERT INTO marketplace_listing " +
                    "(list, id, title, price_minor, currency_code, category, condition, city, cover_photo_id, " +
                    "published_at) " +
                    "VALUES ('mine', 'bike', 'Bike', 1, 'UAH', 'sport', 'used', 'Lviv', 'photo', 1)",
            )
        }

        assertEquals(listOf("active"), query("SELECT status FROM marketplace_listing"))
        assertEquals(emptyList(), query("SELECT id FROM marketplace_order"))
    }

    @Test
    fun version5KeepsTheOrdersWithoutParcels() = runTest {
        createDatabase(version = 5) {
            execSQL(
                "INSERT INTO marketplace_order " +
                    "(id, listing_id, title, price_minor, currency_code, is_mine_to_sell, person_id, person_name, " +
                    "status, created_at) " +
                    "VALUES ('order', 'bike', 'Bike', 1, 'UAH', 0, 'marko', 'Marko', 'paid', 1)",
            )
        }

        assertEquals(listOf("order"), query("SELECT id FROM marketplace_order WHERE parcel_number IS NULL"))
    }

    @Test
    fun version6KeepsEverythingAndGetsSubscriptions() = runTest {
        createDatabase(version = 6) {
            execSQL("INSERT INTO chat_contact (id, name, email) VALUES ('danylo', 'Danylo', 'danylo@example.com')")
        }

        assertEquals(listOf("danylo"), query("SELECT id FROM chat_contact"))
        assertEquals(emptyList(), query("SELECT id FROM subscriptions_subscription"))
        assertEquals(emptyList(), query("SELECT id FROM subscriptions_service"))
    }

    @Test
    fun version7KeepsTheSubscriptionsWithoutACard() = runTest {
        createDatabase(version = 7) {
            execSQL(
                "INSERT INTO subscriptions_subscription " +
                    "(id, name, amount_minor, currency_code, period, first_on, category) " +
                    "VALUES ('gym', 'Gym', 1, 'UAH', 'month', '2026-12-26', 'health')",
            )
        }

        val withoutACard = "SELECT id FROM subscriptions_subscription WHERE card_id IS NULL AND charge_status IS NULL"
        assertEquals(listOf("gym"), query(withoutACard))
    }

    @Test
    fun version8KeepsTheCardsAsOpen() = runTest {
        createDatabase(version = 8) {
            execSQL(
                "INSERT INTO accounts_account " +
                    "(id, name, iban, currency_code, currency_fraction_digits, balance_minor, position) " +
                    "VALUES ('main', 'Main', 'UA21', 'UAH', 2, 0, 0)",
            )
            execSQL(
                "INSERT INTO accounts_card " +
                    "(id, account_id, network, number, expiry_month, expiry_year, cvv, holder, is_frozen, position) " +
                    "VALUES ('visa', 'main', 'visa', '4111111111111111', 8, 2029, '417', 'OLENA', 0, 0)",
            )
        }

        assertEquals(listOf("visa"), query("SELECT id FROM accounts_card WHERE closed_at IS NULL"))
    }

    @Test
    fun version9KeepsTheExpensesAsTypedIn() = runTest {
        createDatabase(version = 9) {
            execSQL(
                "INSERT INTO split_group (id, name, currency_code, currency_fraction_digits, position) " +
                    "VALUES ('lviv', 'Weekend in Lviv', 'UAH', 2, 1)",
            )
            execSQL(
                "INSERT INTO split_member (group_id, id, name, is_me, is_removed, position) " +
                    "VALUES ('lviv', 'me', 'Me', 1, 0, 1)",
            )
            listOf("taxi", "hotel").forEachIndexed { index, id ->
                execSQL(
                    "INSERT INTO split_expense (id, group_id, title, amount_minor, paid_by, split_kind, position) " +
                        "VALUES ('$id', 'lviv', 'Paid', 100, 'me', 'equal', $index)",
                )
            }
        }

        assertEquals(
            listOf("taxi", "hotel"),
            query("SELECT id FROM split_expense WHERE bank_payment_id IS NULL ORDER BY position"),
        )
    }

    @Test
    fun version10SendsTheGroupsWithAnIdForMeInEach() = runTest {
        createDatabase(version = 10) {
            listOf("flat", "trip").forEachIndexed { index, group ->
                execSQL(
                    "INSERT INTO split_group (id, name, currency_code, currency_fraction_digits, position) " +
                        "VALUES ('$group', '$group', 'UAH', 2, ${index + 1})",
                )
                execSQL(
                    "INSERT INTO split_member (group_id, id, name, is_me, is_removed, position) VALUES " +
                        "('$group', 'me', 'Me', 1, 0, 1), ('$group', '$group-olena', 'Olena', 0, 1, 2)",
                )
                execSQL(
                    "INSERT INTO split_expense (id, group_id, title, amount_minor, paid_by, split_kind, position) " +
                        "VALUES ('$group-taxi', '$group', 'Taxi', 100, 'me', 'equal', 1)",
                )
                execSQL(
                    "INSERT INTO split_expense_participant (expense_id, member_id, position) VALUES " +
                        "('$group-taxi', 'me', 1), ('$group-taxi', '$group-olena', 2)",
                )
            }
            execSQL(
                "INSERT INTO split_settlement " +
                    "(id, group_id, from_member_id, to_member_id, amount_minor, position) " +
                    "VALUES ('cash', 'trip', 'trip-olena', 'me', 50, 1)",
            )
        }

        val myIds = query("SELECT id FROM split_member WHERE is_me = 1 ORDER BY group_id")
        assertEquals(2, myIds.toSet().size)
        myIds.forEach { Uuid.parse(it) }
        assertEquals(myIds, query("SELECT paid_by FROM split_expense ORDER BY group_id"))
        assertEquals(
            myIds,
            query("SELECT member_id FROM split_expense_participant WHERE position = 1 ORDER BY expense_id"),
        )
        assertEquals(myIds.last(), query("SELECT to_member_id FROM split_settlement").single())
        assertEquals(emptyList(), query("SELECT \"table\" FROM pragma_foreign_key_check"))
        assertEquals(
            listOf(
                "group flat", "group trip",
                "member flat-olena", "member trip-olena",
                "expense flat-taxi", "expense trip-taxi",
                "settlement cash",
                "member_removal flat-olena", "member_removal trip-olena",
            ),
            query("SELECT kind || ' ' || item_id FROM split_outbox ORDER BY position"),
        )
        val changeIds = query("SELECT change_id FROM split_outbox WHERE kind = 'expense'")
        assertEquals(2, changeIds.toSet().size)
        changeIds.forEach { Uuid.parse(it) }
    }

    @Test
    fun version11MakesMeTheOwnerAndAsksForTheGroupsAgain() = runTest {
        createDatabase(version = 11) {
            execSQL(
                "INSERT INTO split_group " +
                    "(id, name, currency_code, currency_fraction_digits, position, synced_version) " +
                    "VALUES ('lviv', 'Weekend in Lviv', 'UAH', 2, 1, 7)",
            )
            execSQL(
                "INSERT INTO split_member (group_id, id, name, is_me, is_removed, position) VALUES " +
                    "('lviv', 'mine', 'Me', 1, 0, 1), ('lviv', 'olena', 'Olena', 0, 0, 2)",
            )
        }

        assertEquals(listOf("mine"), query("SELECT id FROM split_member WHERE is_owner = 1 AND has_account = 1"))
        assertEquals(listOf("lviv"), query("SELECT id FROM split_group WHERE synced_version = 0"))
    }

    @Test
    fun version12KeepsTheAccountsAsCurrentAndAsksForAllAgain() = runTest {
        createDatabase(version = 12) {
            execSQL(
                "INSERT INTO accounts_account " +
                    "(id, name, iban, currency_code, currency_fraction_digits, balance_minor, position) " +
                    "VALUES ('main', 'Main', 'UA21', 'UAH', 2, 0, 0)",
            )
            execSQL("INSERT INTO accounts_sync (id, version) VALUES (1, 7)")
        }

        assertEquals(
            listOf("main"),
            query("SELECT id FROM accounts_account WHERE kind = 'current' AND rate_basis_points IS NULL"),
        )
        assertEquals(listOf("0"), query("SELECT version FROM accounts_sync"))
    }

    @Test
    fun version13KeepsTheAccountsAndGetsLoans() = runTest {
        createDatabase(version = 13) {
            execSQL("INSERT INTO accounts_sync (id, version) VALUES (1, 7)")
        }

        assertEquals(listOf("7"), query("SELECT version FROM accounts_sync"))
        listOf("loans_loan", "loans_payment", "loans_application", "loans_terms").forEach { table ->
            assertEquals(emptyList(), query("SELECT * FROM $table"))
        }
    }

    @Test
    fun version14KeepsTheSubscriptionsAndGetsTickets() = runTest {
        createDatabase(version = 14) {
            execSQL(
                "INSERT INTO subscriptions_service (id, name, category, color) " +
                    "VALUES ('netflix', 'Netflix', 'entertainment', '#E50914')",
            )
        }

        assertEquals(listOf("netflix"), query("SELECT id FROM subscriptions_service"))
        listOf("tickets_city", "tickets_order", "tickets_ticket").forEach { table ->
            assertEquals(emptyList(), query("SELECT * FROM $table"))
        }
    }

    @Test
    fun version15KeepsTheTicketsForTrains() = runTest {
        createDatabase(version = 15) {
            execSQL(
                "INSERT INTO tickets_order (id, status, event_id, title, starts_at, time_zone, plan_id, total_minor, " +
                    "currency_code, train_number, train_from_city, train_to_city, train_arrives_at) VALUES " +
                    "('a', 'paid', 'e', 'Train 101', 1, 'Europe/Kyiv', 'day-5', 100, 'UAH', '101', 'KYI', 'LVI', 2)",
            )
            execSQL(
                "INSERT INTO tickets_ticket (order_id, seat_id, position, section, number, seat_class, price_minor) " +
                    "VALUES ('a', '1-7', 0, '1', '7', 'second', 100)",
            )
        }

        assertEquals(listOf("a"), query("SELECT id FROM tickets_order WHERE film_id IS NULL AND train_number = '101'"))
        assertEquals(listOf("1-7"), query("SELECT seat_id FROM tickets_ticket WHERE seat_row IS NULL"))
    }

    private fun createDatabase(version: Int, fill: SQLiteConnection.() -> Unit) {
        val schema = Json.parseToJsonElement(
            File("schemas/${PlazaDatabase::class.qualifiedName}/$version.json").readText(),
        ).jsonObject.getValue("database").jsonObject
        BundledSQLiteDriver().open(file.path).use { connection ->
            schema.getValue("entities").jsonArray.forEach { entity ->
                val table = entity.text("tableName")
                val indices = entity.jsonObject["indices"] ?: JsonArray(emptyList())
                (listOf(entity) + indices.jsonArray).forEach {
                    connection.execSQL(it.text("createSql").replace("\${TABLE_NAME}", table))
                }
            }
            schema.getValue("setupQueries").jsonArray.forEach { connection.execSQL(it.jsonPrimitive.content) }
            connection.execSQL("PRAGMA user_version = $version")
            connection.fill()
        }
    }

    private fun JsonElement.text(key: String): String = jsonObject.getValue(key).jsonPrimitive.content

    private suspend fun query(sql: String): List<String> {
        val database = Room.databaseBuilder(file.path) { PlazaDatabaseConstructor.initialize() }
            .addMigrations(*plazaMigrations)
            .buildPlazaDatabase(BundledSQLiteDriver())
        return try {
            database.useReaderConnection { connection ->
                connection.usePrepared(sql) { statement ->
                    buildList { while (statement.step()) add(statement.getText(0)) }
                }
            }
        } finally {
            database.close()
        }
    }
}
