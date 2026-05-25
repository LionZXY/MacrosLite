package uk.kulikov.macroslite

import com.russhwolf.settings.PreferencesSettings
import uk.kulikov.macroslite.core.SettingsRepository
import uk.kulikov.macroslite.db.DbDriverFactory
import uk.kulikov.macroslite.db.createDatabase
import java.util.prefs.Preferences

class DesktopAppContainer : BaseAppContainer(
    db = createDatabase(DbDriverFactory()),
    settings = SettingsRepository(
        PreferencesSettings(Preferences.userRoot().node("macroslite"))
    ),
)
