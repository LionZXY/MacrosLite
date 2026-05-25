package uk.kulikov.macroslite.core

import com.russhwolf.settings.Settings
import com.russhwolf.settings.contains
import uk.kulikov.macroslite.network.OffCredentials
import uk.kulikov.macroslite.network.ServerCredentials

class SettingsRepository(private val store: Settings) {
    private object K {
        const val SRV_URL = "server.baseUrl"
        const val SRV_USER = "server.user"
        const val SRV_PASS = "server.password"
        const val OFF_USER = "off.user"
        const val OFF_PASS = "off.password"
        const val LAST_SYNC = "lastSyncAt"
    }

    fun getServerCredentials(): ServerCredentials? {
        if (K.SRV_URL !in store || K.SRV_USER !in store) return null
        return ServerCredentials(
            baseUrl = store.getString(K.SRV_URL, ""),
            user    = store.getString(K.SRV_USER, ""),
            password = store.getString(K.SRV_PASS, ""),
        )
    }
    fun setServerCredentials(c: ServerCredentials) {
        store.putString(K.SRV_URL, c.baseUrl)
        store.putString(K.SRV_USER, c.user)
        store.putString(K.SRV_PASS, c.password)
    }

    fun getOffCredentials(): OffCredentials? {
        if (K.OFF_USER !in store) return null
        return OffCredentials(
            user = store.getString(K.OFF_USER, ""),
            password = store.getString(K.OFF_PASS, ""),
        )
    }
    fun setOffCredentials(c: OffCredentials) {
        store.putString(K.OFF_USER, c.user)
        store.putString(K.OFF_PASS, c.password)
    }

    fun setLastSync(ts: Long) = store.putLong(K.LAST_SYNC, ts)
    fun getLastSync(): Long = store.getLong(K.LAST_SYNC, 0L)
}
