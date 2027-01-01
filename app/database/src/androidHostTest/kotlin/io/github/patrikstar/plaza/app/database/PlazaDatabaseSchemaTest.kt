package io.github.patrikstar.plaza.app.database

import androidx.room3.Room
import androidx.room3.useReaderConnection
import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.github.patrikstar.plaza.core.database.buildPlazaDatabase
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.test.runTest

/**
 * The database is created from nothing on a real SQLite file, and matches the schema exported to `schemas/` and
 * committed with it: a schema change regenerates the JSON in the same commit, and this test fails until it does.
 */
class PlazaDatabaseSchemaTest {

    private val directory = createTempDirectory("plaza-db").toFile()
    private val database = Room.databaseBuilder(File(directory, PlazaDatabase.FILE_NAME).path) {
        PlazaDatabaseConstructor.initialize()
    }.buildPlazaDatabase(BundledSQLiteDriver())

    @AfterTest
    fun close() {
        database.close()
        directory.deleteRecursively()
    }

    @Test
    fun createsEveryFeaturesTables() = runTest {
        val tables = query("SELECT name FROM sqlite_master WHERE type = 'table'").toSet()

        assertTrue(
            tables.containsAll(
                listOf(
                    "accounts_account",
                    "accounts_card",
                    "accounts_transaction",
                    "accounts_sync",
                    "budget",
                    "budget_category",
                    "budget_expense",
                    "chat_contact",
                    "chat_conversation",
                    "chat_participant",
                    "chat_message",
                    "chat_reaction",
                    "chat_outbox",
                    "loans_loan",
                    "loans_payment",
                    "loans_application",
                    "loans_terms",
                    "marketplace_listing",
                    "marketplace_order",
                    "split_group",
                    "split_member",
                    "split_outbox",
                    "split_expense",
                    "split_expense_participant",
                    "split_settlement",
                    "subscriptions_service",
                    "subscriptions_subscription",
                    "tickets_city",
                    "tickets_order",
                    "tickets_ticket",
                    "transfers_payment",
                    "transfers_person_transfer",
                    "transfers_recipient",
                    "transfers_sync",
                ),
            ),
            "Tables: $tables",
        )
    }

    @Test
    fun matchesTheExportedSchema() = runTest {
        val exported = File(SCHEMA_DIRECTORY, "${PlazaDatabase.VERSION}.json").readText()
        val exportedHash = Regex(""""identityHash"\s*:\s*"(\w+)"""").find(exported)!!.groupValues[1]

        val createdHash = query("SELECT identity_hash FROM room_master_table").single()

        assertEquals(exportedHash, createdHash)
    }

    @Test
    fun enforcesForeignKeys() = runTest {
        assertEquals(listOf("1"), query("PRAGMA foreign_keys"))
    }

    private suspend fun query(sql: String): List<String> = database.useReaderConnection { connection ->
        connection.usePrepared(sql) { statement ->
            buildList { while (statement.step()) add(statement.getText(0)) }
        }
    }

    private companion object {
        /** Gradle runs host tests in the module's directory. */
        val SCHEMA_DIRECTORY = File("schemas/${PlazaDatabase::class.qualifiedName}")
    }
}
