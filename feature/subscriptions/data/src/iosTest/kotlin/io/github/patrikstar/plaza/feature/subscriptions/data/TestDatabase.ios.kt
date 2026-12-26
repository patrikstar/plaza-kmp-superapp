package io.github.patrikstar.plaza.feature.subscriptions.data

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.github.patrikstar.plaza.app.database.PlazaDatabase
import io.github.patrikstar.plaza.app.database.inMemoryPlazaDatabase

internal actual fun inMemoryDatabase(): PlazaDatabase = inMemoryPlazaDatabase(BundledSQLiteDriver())
