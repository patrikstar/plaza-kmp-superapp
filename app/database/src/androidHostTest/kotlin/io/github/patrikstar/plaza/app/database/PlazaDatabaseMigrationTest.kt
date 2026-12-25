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
