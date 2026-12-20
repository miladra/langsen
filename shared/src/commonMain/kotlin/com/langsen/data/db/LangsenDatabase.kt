package com.langsen.data.db

import app.cash.sqldelight.db.SqlDriver
import com.langsen.db.LangsenDb

fun createDatabase(driver: SqlDriver): LangsenDb {
    driver.execute(null, "PRAGMA foreign_keys = ON", 0)
    return LangsenDb(driver)
}
