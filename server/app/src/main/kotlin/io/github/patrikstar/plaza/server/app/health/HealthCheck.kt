package io.github.patrikstar.plaza.server.app.health

import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction
import org.slf4j.LoggerFactory

internal fun interface HealthCheck {
    suspend fun isHealthy(): Boolean
}

/** Healthy while the database answers a query: without it the server can't serve anyone. */
internal class DatabaseHealthCheck(private val database: Database) : HealthCheck {

    private val logger = LoggerFactory.getLogger(DatabaseHealthCheck::class.java)

    override suspend fun isHealthy(): Boolean = try {
        // JDBC blocks its thread, so it must not run on Ktor's.
        withContext(Dispatchers.IO) {
            transaction(database) { exec("SELECT 1") }
        }
        true
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (exception: Exception) {
        logger.warn("The database doesn't answer", exception)
        false
    }
}
