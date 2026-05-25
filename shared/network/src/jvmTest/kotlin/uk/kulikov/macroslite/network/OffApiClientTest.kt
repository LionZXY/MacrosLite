package uk.kulikov.macroslite.network

import io.ktor.client.engine.mock.*
import io.ktor.http.*
import io.ktor.utils.io.ByteReadChannel
import kotlinx.coroutines.test.runTest
import kotlin.test.*

class OffApiClientTest {

    private fun mockEngine(json: String, expectedPath: String): MockEngine = MockEngine { req ->
        assertTrue(req.url.encodedPath.startsWith(expectedPath), "path = ${req.url.encodedPath}")
        respond(ByteReadChannel(json), HttpStatusCode.OK, headersOf(HttpHeaders.ContentType, "application/json"))
    }

    @Test fun barcode_lookup_parses_response() = runTest {
        val payload = """{"status":1,"code":"123","product":{"code":"123","product_name":"Oats","brands":"Quaker","nutriments":{"energy-kcal_100g":379,"proteins_100g":13,"fat_100g":7,"carbohydrates_100g":67},"image_url":"http://x/y.jpg"}}"""
        val engine = mockEngine(payload, "/api/v2/product/123.json")
        val client = OffApiClient(OffCredentials("u", "p"), engine = engine)
        val r = client.lookupByBarcode("123")
        assertEquals(1, r.status)
        assertEquals("Oats", r.product?.productName)
        assertEquals(379.0, r.product?.nutriments?.energyKcal100g)
    }

    @Test fun mapper_handles_kj_only() {
        val p = OffProduct(code = "1", productName = "x", nutriments = OffNutriments(energyKj100g = 1000.0))
        val f = p.toFood("new", now = 1L)
        // 1000 kJ ≈ 239 kcal
        assertEquals(239.0, kotlin.math.round(f.per100gCalories))
    }
}
