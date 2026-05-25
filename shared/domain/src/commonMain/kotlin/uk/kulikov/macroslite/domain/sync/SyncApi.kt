package uk.kulikov.macroslite.domain.sync

import uk.kulikov.macroslite.api.SyncPullResponse
import uk.kulikov.macroslite.api.SyncPushRequest
import uk.kulikov.macroslite.api.SyncPushResponse

interface MacrosSyncApi {
    suspend fun pull(since: Long): SyncPullResponse
    suspend fun push(req: SyncPushRequest): SyncPushResponse
}

sealed interface SyncResult {
    data class Ok(val pulledRows: Int, val pushedRows: Int, val serverNow: Long) : SyncResult
    data class Error(val message: String, val cause: Throwable? = null) : SyncResult
}
