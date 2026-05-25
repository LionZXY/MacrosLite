package uk.kulikov.macroslite.network

import io.ktor.client.HttpClient
import io.ktor.client.HttpClientConfig
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import io.ktor.client.plugins.auth.Auth
import io.ktor.client.plugins.auth.providers.BasicAuthCredentials
import io.ktor.client.plugins.auth.providers.basic
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.plugins.logging.Logging
import io.ktor.serialization.kotlinx.json.json
import kotlinx.serialization.json.Json

object HttpClientFactory {

    val json: Json = Json {
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    fun create(
        engine: HttpClientEngine? = null,
        basicAuth: BasicAuthCredentials? = null,
        userAgent: String = "MacrosLite/1.0",
        block: HttpClientConfig<*>.() -> Unit = {},
    ): HttpClient {
        val config: HttpClientConfig<*>.() -> Unit = {
            install(ContentNegotiation) { json(this@HttpClientFactory.json) }
            install(HttpTimeout) {
                requestTimeoutMillis = 15_000
                connectTimeoutMillis = 10_000
                socketTimeoutMillis = 15_000
            }
            install(UserAgent) { agent = userAgent }
            if (basicAuth != null) {
                install(Auth) { basic { credentials { basicAuth }; sendWithoutRequest { true } } }
            }
            install(Logging)
            block()
        }
        return if (engine == null) HttpClient(config) else HttpClient(engine, config)
    }
}
