package uk.kulikov.macroslite

import com.russhwolf.settings.NSUserDefaultsSettings
import platform.Foundation.NSUserDefaults
import uk.kulikov.macroslite.core.SettingsRepository
import uk.kulikov.macroslite.db.DbDriverFactory
import uk.kulikov.macroslite.db.createDatabase

class IosAppContainer : BaseAppContainer(
    db = createDatabase(DbDriverFactory()),
    settings = SettingsRepository(
        NSUserDefaultsSettings(NSUserDefaults.standardUserDefaults)
    ),
)
