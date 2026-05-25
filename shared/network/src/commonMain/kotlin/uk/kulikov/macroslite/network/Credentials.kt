package uk.kulikov.macroslite.network

data class ServerCredentials(
    val baseUrl: String,
    val user: String,
    val password: String,
)

data class OffCredentials(
    val user: String,
    val password: String,
    val userAgent: String = "MacrosLite/1.0 (n@kulikov.uk)",
)
