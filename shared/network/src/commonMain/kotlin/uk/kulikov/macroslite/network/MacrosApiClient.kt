package uk.kulikov.macroslite.network

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.auth.providers.BasicAuthCredentials
import io.ktor.client.request.get
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import uk.kulikov.macroslite.api.ApiRoutes
import uk.kulikov.macroslite.api.SyncPullResponse
import uk.kulikov.macroslite.api.SyncPushRequest
import uk.kulikov.macroslite.api.SyncPushResponse
import uk.kulikov.macroslite.domain.sync.MacrosSyncApi

class MacrosApiClient(
    private val creds: ServerCredentials,
    engine: HttpClientEngine? = null,
) : MacrosSyncApi {

    val http: HttpClient = HttpClientFactory.create(
        engine = engine,
        basicAuth = BasicAuthCredentials(creds.user, creds.password),
        userAgent = "MacrosLite/1.0 (client)",
    )

    private fun url(path: String): String = creds.baseUrl.trimEnd('/') + path

    suspend fun authCheck(): Boolean {
        val r: HttpResponse = http.post(url(ApiRoutes.AUTH_CHECK))
        return r.status == HttpStatusCode.OK
    }

    override suspend fun pull(since: Long): SyncPullResponse =
        http.get(url("${ApiRoutes.SYNC}?${ApiRoutes.SINCE_PARAM}=$since")).body()

    override suspend fun push(req: SyncPushRequest): SyncPushResponse =
        http.post(url(ApiRoutes.SYNC)) {
            contentType(ContentType.Application.Json)
            setBody(req)
        }.body()

    fun close() = http.close()
}
