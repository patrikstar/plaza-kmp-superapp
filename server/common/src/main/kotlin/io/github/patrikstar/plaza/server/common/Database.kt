package io.github.patrikstar.plaza.server.common

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jetbrains.exposed.v1.core.Column
import org.jetbrains.exposed.v1.core.LikePattern
import org.jetbrains.exposed.v1.core.Op
import org.jetbrains.exposed.v1.core.like
import org.jetbrains.exposed.v1.jdbc.Database
import org.jetbrains.exposed.v1.jdbc.transactions.transaction

/**
 * Runs [block] as one transaction, together with what it does through other features' records such as the [Ledger]: if it
 * throws, nothing it wrote is kept. JDBC blocks its thread, so it runs on the IO dispatcher and not on Ktor's threads.
 */
suspend fun <R> Database.inTransaction(block: () -> R): R = withContext(Dispatchers.IO) {
    transaction(this@inTransaction) { block() }
}

/** Has [text] anywhere in it, as a person typed it: `%` and `_` are ordinary characters. */
infix fun Column<String>.hasText(text: String): Op<Boolean> =
    this like (LikePattern("%", LIKE_ESCAPE) + LikePattern.ofLiteral(text, LIKE_ESCAPE) + "%")

private const val LIKE_ESCAPE = '\\'
