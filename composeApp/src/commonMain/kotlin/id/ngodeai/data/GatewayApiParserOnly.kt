package id.ngodeai.data

/**
 * GatewayApi tanpa HttpClient — hanya butuh parser untuk unit test.
 * (K1: GatewayApi dibuat berikutnya; parser murni ini dipakai test klasifikasi.)
 */
class GatewayApiParserOnly {
    fun parseModels(body: String): List<id.ngodeai.data.model.ModelInfo> {
        val data = kotlinx.serialization.json.Json.parseToJsonElement(body)
            .let { it as? kotlinx.serialization.json.JsonObject }
            ?.get("data") as? kotlinx.serialization.json.JsonArray ?: return emptyList()
        return data.mapNotNull { el ->
            val m = el as? kotlinx.serialization.json.JsonObject ?: return@mapNotNull null
            val id = (m["id"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: return@mapNotNull null
            val pricing = m["pricing_usd"] as? kotlinx.serialization.json.JsonObject
            val costIn = (pricing?.get("input") as? kotlinx.serialization.json.JsonPrimitive)?.content?.toDoubleOrNull() ?: 0.0
            id.ngodeai.data.model.ModelInfo(
                id = id,
                name = (m["name"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: id,
                plan = (m["plan_class"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: "standard",
                tier = (m["route_tier"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: "shared",
                active = ((m["status"] as? kotlinx.serialization.json.JsonPrimitive)?.content ?: "active") == "active",
                ctx = (m["context_window"] as? kotlinx.serialization.json.JsonPrimitive)?.content?.toIntOrNull() ?: 0,
                costIn = costIn,
                costOut = (pricing?.get("output") as? kotlinx.serialization.json.JsonPrimitive)?.content?.toDoubleOrNull() ?: 0.0,
                free = id.endsWith(":free") || costIn == 0.0,
            )
        }
    }
}
