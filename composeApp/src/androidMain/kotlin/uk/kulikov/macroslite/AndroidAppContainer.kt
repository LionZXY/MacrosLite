package uk.kulikov.macroslite

import android.content.Context
import com.russhwolf.settings.SharedPreferencesSettings
import uk.kulikov.macroslite.core.SettingsRepository
import uk.kulikov.macroslite.db.DbDriverFactory
import uk.kulikov.macroslite.db.createDatabase

class AndroidAppContainer(context: Context) : BaseAppContainer(
    db = createDatabase(DbDriverFactory(context.applicationContext)),
    settings = SettingsRepository(
        SharedPreferencesSettings(context.applicationContext.getSharedPreferences("macros", Context.MODE_PRIVATE))
    ),
)
