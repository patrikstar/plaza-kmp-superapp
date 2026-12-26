package io.github.patrikstar.plaza.feature.subscriptions.data

import io.github.patrikstar.plaza.app.database.PlazaDatabase

/** A fresh app database in memory, on a real SQLite: the queries, constraints and Flows under test are Room's own. */
internal expect fun inMemoryDatabase(): PlazaDatabase
