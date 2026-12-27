package io.github.patrikstar.plaza.app.database.testing

import androidx.sqlite.driver.bundled.BundledSQLiteDriver
import io.github.patrikstar.plaza.app.database.PlazaDatabase
import io.github.patrikstar.plaza.app.database.inMemoryPlazaDatabase

public actual fun inMemoryDatabase(): PlazaDatabase = inMemoryPlazaDatabase(BundledSQLiteDriver())
