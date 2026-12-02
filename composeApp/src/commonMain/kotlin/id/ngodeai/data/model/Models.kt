package id.ngodeai.data.model

import kotlinx.serialization.Serializable

@Serializable
data class ModelInfo(
    val id: String,
    val name: String = id,
    val plan: String = "standard",
    val tier: String = "shared",
    val free: Boolean = false,
    val active: Boolean = true,
    val ctx: Int = 0,
    val costIn: Double = 0.0,
    val costOut: Double = 0.0,
)

@Serializable
data class NgodeSettings(
    val provider: String = "ngodeai",           // ngodeai | custom
    val model: String = "",
    val projectDir: String = "/sdcard",
    val ngodeaiApiKey: String = "",
    val customApiKey: String = "",
    val customBaseUrl: String = "",              // wajib utk provider custom
)

@Serializable
data class ChatMessage(
    val role: String,                            // user | assistant | error
    val content: String,
    val ms: Long = 0,                            // durasi eksekusi
    val chars: Int = 0,
    val feed: List<ToolFeedItem> = emptyList(),  // tool-call dari agent (v0.4)
)

@Serializable
data class ToolFeedItem(
    val tool: String,                            // bash | edit | view | ...
    val command: String = "",
    val output: String = "",
    val exit: Int? = null,
)

@Serializable
data class PingResult(val ok: Boolean, val ms: Long, val error: String? = null)
