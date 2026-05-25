package uk.kulikov.macroslite.network

import io.ktor.client.HttpClient
import io.ktor.client.call.body
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.plugins.auth.providers.BasicAuthCredentials
import io.ktor.client.request.forms.FormDataContent
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.request.post
import io.ktor.client.request.setBody
import io.ktor.http.Parameters

class OffApiClient(
    private val creds: OffCredentials,
    private val baseUrl: String = "https://world.openfoodfacts.org",
    engine: HttpClientEngine? = null,
) {
    val http: HttpClient = HttpClientFactory.create(
        engine = engine,
        basicAuth = BasicAuthCredentials(creds.user, creds.password),
        userAgent = creds.userAgent,
    )

    suspend fun lookupByBarcode(barcode: String): OffProductResponse =
        http.get("$baseUrl/api/v2/product/$barcode.json") {
            parameter("fields", "code,product_name,brands,nutriments,image_url")
        }.body()

    suspend fun search(query: String, pageSize: Int = 20): OffSearchResponse =
        http.get("$baseUrl/cgi/search.pl") {
            parameter("search_terms", query)
            parameter("json", "1")
            parameter("page_size", pageSize.toString())
            parameter("fields", "code,product_name,brands,nutriments,image_url")
        }.body()

    /** Returns true on HTTP 200..299; OFF returns 200 even on logical failures, so caller treats as best-effort. */
    suspend fun addProduct(
        barcode: String,
        productName: String,
        brand: String?,
        per100gCalories: Double,
        per100gProtein: Double,
        per100gFat: Double,
        per100gCarbs: Double,
    ): Boolean {
        val resp = http.post("$baseUrl/cgi/product_jqm2.php") {
            setBody(FormDataContent(Parameters.build {
                append("code", barcode)
                append("product_name", productName)
                if (!brand.isNullOrBlank()) append("brands", brand)
                append("nutriment_energy-kcal_100g", per100gCalories.toString())
                append("nutriment_proteins_100g", per100gProtein.toString())
                append("nutriment_fat_100g", per100gFat.toString())
                append("nutriment_carbohydrates_100g", per100gCarbs.toString())
                append("user_id", creds.user)
                append("password", creds.password)
            }))
        }
        return resp.status.value in 200..299
    }

    fun close() = http.close()
}
