package uk.kulikov.macroslite.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.native.NativeSqliteDriver

actual class DbDriverFactory {
    actual fun create(): SqlDriver =
        NativeSqliteDriver(MacrosDatabase.Schema, "macros.db")
}
