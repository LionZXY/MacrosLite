package uk.kulikov.macroslite

import uk.kulikov.macroslite.core.SettingsRepository
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.IdGen
import uk.kulikov.macroslite.domain.NowMillis
import uk.kulikov.macroslite.domain.SystemClockMillis
import uk.kulikov.macroslite.domain.Uuid4Gen
import uk.kulikov.macroslite.domain.repo.DailyTargetRepository
import uk.kulikov.macroslite.domain.repo.FoodRepository
import uk.kulikov.macroslite.domain.repo.LogEntryRepository
import uk.kulikov.macroslite.domain.sync.SyncOrchestrator
import uk.kulikov.macroslite.network.MacrosApiClient
import uk.kulikov.macroslite.network.OffApiClient
import uk.kulikov.macroslite.network.OffCacheRepository
import uk.kulikov.macroslite.network.OffCredentials
import uk.kulikov.macroslite.network.ServerCredentials

interface AppContainer {
    val db: MacrosDatabase
    val settings: SettingsRepository
    val now: NowMillis
    val ids: IdGen
    val foodRepo: FoodRepository
    val logRepo: LogEntryRepository
    val targetRepo: DailyTargetRepository

    /** Rebuilt whenever credentials change. */
    fun macrosApi(): MacrosApiClient?
    fun offApi(): OffApiClient?
    fun offCache(): OffCacheRepository?
    fun syncOrchestrator(): SyncOrchestrator?
}

abstract class BaseAppContainer(
    override val db: MacrosDatabase,
    override val settings: SettingsRepository,
) : AppContainer {
    override val now: NowMillis = SystemClockMillis
    override val ids: IdGen = Uuid4Gen
    override val foodRepo by lazy { FoodRepository(db, now, ids) }
    override val logRepo by lazy { LogEntryRepository(db, now, ids) }
    override val targetRepo by lazy { DailyTargetRepository(db, now) }

    private var cachedMacros: Pair<ServerCredentials, MacrosApiClient>? = null
    private var cachedOff: Pair<OffCredentials, OffApiClient>? = null

    override fun macrosApi(): MacrosApiClient? {
        val creds = settings.getServerCredentials() ?: return null
        cachedMacros?.let { if (it.first == creds) return it.second else it.second.close() }
        val client = MacrosApiClient(creds)
        cachedMacros = creds to client
        return client
    }
    override fun offApi(): OffApiClient? {
        val creds = settings.getOffCredentials() ?: return null
        cachedOff?.let { if (it.first == creds) return it.second else it.second.close() }
        val client = OffApiClient(creds)
        cachedOff = creds to client
        return client
    }
    override fun offCache(): OffCacheRepository? =
        offApi()?.let { OffCacheRepository(db, it, now) }
    override fun syncOrchestrator(): SyncOrchestrator? =
        macrosApi()?.let { SyncOrchestrator(db, it, foodRepo, logRepo, targetRepo, now) }
}
