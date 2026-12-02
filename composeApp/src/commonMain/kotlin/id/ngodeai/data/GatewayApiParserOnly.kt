package id.ngodeai.data

import id.ngodeai.data.model.ModelInfo
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Parser models murni (tanpa HttpClient) — dipakai unit test klasifikasi
 * free/paid dan dipakai ulang GatewayApi.
 */
class GatewayApiParserOnly {

    fun parseModels(body: String): List<ModelInfo> {
        val root = Json.parseToJsonElement(body) as? JsonObject ?: return emptyList()
        val data = root["data"] as? JsonArray ?: return emptyList()
        return data.mapNotNull { el ->
            val m = el as? JsonObject ?: return@mapNotNull null
            val mid = (m["id"] as? JsonPrimitive)?.content ?: return@mapNotNull null
            val pricing = m["pricing_usd"] as? JsonObject
            val costIn = (pricing?.get("input") as? JsonPrimitive)?.content?.toDoubleOrNull() ?: 0.0
            ModelInfo(
                id = mid,
                name = (m["name"] as? JsonPrimitive)?.content ?: mid,
                plan = (m["plan_class"] as? JsonPrimitive)?.content ?: "standard",
                tier = (m["route_tier"] as? JsonPrimitive)?.content ?: "shared",
                active = ((m["status"] as? JsonPrimitive)?.content ?: "active") == "active",
                ctx = (m["context_window"] as? JsonPrimitive)?.content?.toIntOrNull() ?: 0,
                costIn = costIn,
                costOut = (pricing?.get("output") as? JsonPrimitive)?.content?.toDoubleOrNull() ?: 0.0,
                free = mid.endsWith(":free") || costIn == 0.0,
            )
        }
    }
}
