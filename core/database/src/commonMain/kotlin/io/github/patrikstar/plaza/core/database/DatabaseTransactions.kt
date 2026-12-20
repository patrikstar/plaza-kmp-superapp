package io.github.patrikstar.plaza.core.database

import androidx.room3.RoomDatabase
import androidx.room3.withWriteTransaction

/**
 * Runs a read-modify-write as one SQLite transaction, for a repository that sees only its DAO (ADR-026): DAO calls
 * made inside [write] join it. Bound once by the app's database module.
 */
public interface DatabaseTransactions {
    /**
     * Runs [block] in an `IMMEDIATE` transaction: it holds the write lock from the start, so two writes can't read
     * the same state and both commit. If [block] throws, nothing it wrote is kept.
     */
    public suspend fun <R> write(block: suspend () -> R): R
}

/** Transactions of this database. */
public fun RoomDatabase.transactions(): DatabaseTransactions = object : DatabaseTransactions {
    override suspend fun <R> write(block: suspend () -> R): R = withWriteTransaction { block() }
}
