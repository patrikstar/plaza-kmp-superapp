package io.github.patrikstar.plaza.app.database.testing

import io.github.patrikstar.plaza.app.database.PlazaDatabase

/** A fresh app database in memory, on a real SQLite: the queries, constraints and Flows under test are Room's own. */
public expect fun inMemoryDatabase(): PlazaDatabase
