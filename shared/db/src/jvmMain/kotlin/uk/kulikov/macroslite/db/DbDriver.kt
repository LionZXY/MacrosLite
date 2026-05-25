package uk.kulikov.macroslite.db

import app.cash.sqldelight.db.SqlDriver
import app.cash.sqldelight.driver.jdbc.sqlite.JdbcSqliteDriver
import java.io.File
import java.util.Properties

actual class DbDriverFactory(private val dbFile: File? = null) {
    actual fun create(): SqlDriver {
        val url = if (dbFile == null) JdbcSqliteDriver.IN_MEMORY
                  else "jdbc:sqlite:${dbFile.absolutePath}"
        val driver = JdbcSqliteDriver(url, Properties())
        MacrosDatabase.Schema.create(driver)
        return driver
    }
}
