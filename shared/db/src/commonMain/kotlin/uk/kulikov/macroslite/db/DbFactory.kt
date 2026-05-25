package uk.kulikov.macroslite.db

import app.cash.sqldelight.db.SqlDriver

expect class DbDriverFactory {
    fun create(): SqlDriver
}

fun createDatabase(factory: DbDriverFactory): MacrosDatabase =
    MacrosDatabase(factory.create())
