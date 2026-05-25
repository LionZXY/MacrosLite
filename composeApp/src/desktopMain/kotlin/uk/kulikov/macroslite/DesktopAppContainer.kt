package uk.kulikov.macroslite

import com.russhwolf.settings.PreferencesSettings
import uk.kulikov.macroslite.core.SettingsRepository
import uk.kulikov.macroslite.db.DbDriverFactory
import uk.kulikov.macroslite.db.createDatabase
import java.io.File
import java.util.prefs.Preferences

class DesktopAppContainer : BaseAppContainer(
    db = createDatabase(
        DbDriverFactory(
            File(System.getProperty("user.home"), ".macroslite/macros.db")
                .also { it.parentFile?.mkdirs() }
        )
    ),
    settings = SettingsRepository(
        PreferencesSettings(Preferences.userRoot().node("uk.kulikov.macroslite"))
    ),
)
