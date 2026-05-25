package uk.kulikov.macroslite.network

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import uk.kulikov.macroslite.db.MacrosDatabase
import uk.kulikov.macroslite.domain.NowMillis

class OffCacheRepository(
    private val db: MacrosDatabase,
    private val client: OffApiClient,
    private val now: NowMillis,
    private val ttlMs: Long = 30L * 24 * 60 * 60 * 1000,
    private val json: Json = HttpClientFactory.json,
    private val io: CoroutineDispatcher = Dispatchers.Default,
) {
    private val barcodeListSerializer = ListSerializer(String.serializer())

    suspend fun lookupBarcode(barcode: String, forceFresh: Boolean = false): OffProductResponse? = withContext(io) {
        val cached = db.macrosQueries.selectProductCache(barcode).executeAsOneOrNull()
        val fresh = cached != null && (now.now() - cached.fetched_at) < ttlMs
        if (!forceFresh && cached != null && fresh) {
            return@withContext json.decodeFromString(OffProductResponse.serializer(), cached.json)
        }
        try {
            val live = client.lookupByBarcode(barcode)
            db.macrosQueries.upsertProductCache(barcode, json.encodeToString(OffProductResponse.serializer(), live), now.now())
            live
        } catch (_: Throwable) {
            cached?.let { json.decodeFromString(OffProductResponse.serializer(), it.json) }
        }
    }

    suspend fun search(query: String): OffSearchResponse = withContext(io) {
        val cached = db.macrosQueries.selectSearchCache(query).executeAsOneOrNull()
        val fresh = cached != null && (now.now() - cached.fetched_at) < ttlMs
        if (cached != null && fresh) {
            val barcodes = json.decodeFromString(barcodeListSerializer, cached.barcodes_json)
            val products = barcodes.mapNotNull { lookupBarcode(it)?.product }
            return@withContext OffSearchResponse(count = products.size, page = 1, products = products)
        }
        val live = client.search(query)
        val codes = live.products.mapNotNull { it.code }
        db.macrosQueries.upsertSearchCache(query, json.encodeToString(barcodeListSerializer, codes), now.now())
        // also store each individual product
        live.products.forEach { p ->
            p.code?.let { code ->
                val wrapped = OffProductResponse(status = 1, code = code, product = p)
                db.macrosQueries.upsertProductCache(code, json.encodeToString(OffProductResponse.serializer(), wrapped), now.now())
            }
        }
        live
    }

    suspend fun prune() = withContext(io) {
        val cutoff = now.now() - ttlMs
        db.macrosQueries.pruneCacheOlderThan(cutoff)
        db.macrosQueries.pruneSearchCacheOlderThan(cutoff)
    }
}
