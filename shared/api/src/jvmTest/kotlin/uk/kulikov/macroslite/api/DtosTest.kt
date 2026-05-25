package uk.kulikov.macroslite.api

import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals

class DtosTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test fun food_roundtrip() {
        val dto = FoodDto(
            id = "f1", source = "custom", offBarcode = "1234",
            name = "Oats", brand = "Quaker",
            per100gCalories = 379.0, per100gProteinG = 13.0,
            per100gFatG = 7.0, per100gCarbsG = 67.0,
            imageUrl = null, updatedAt = 1L, deleted = false,
        )
        val encoded = json.encodeToString(FoodDto.serializer(), dto)
        val decoded = json.decodeFromString(FoodDto.serializer(), encoded)
        assertEquals(dto, decoded)
    }

    @Test fun sync_push_request_with_partial_payload() {
        val req = SyncPushRequest(
            foods = listOf(),
            logEntries = listOf(
                LogEntryDto("l1", "2026-05-25", "BREAKFAST", "f1", 140.0, 1L, false)
            ),
            dailyTarget = null,
        )
        val encoded = json.encodeToString(SyncPushRequest.serializer(), req)
        val decoded = json.decodeFromString(SyncPushRequest.serializer(), encoded)
        assertEquals(req, decoded)
    }

    @Test fun log_entry_meal_field_uses_uppercase_strings() {
        val e = LogEntryDto("l", "2026-05-25", "BREAKFAST", "f", 100.0, 1L, false)
        val encoded = json.encodeToString(LogEntryDto.serializer(), e)
        kotlin.test.assertTrue(encoded.contains("\"meal\":\"BREAKFAST\""))
    }
}
