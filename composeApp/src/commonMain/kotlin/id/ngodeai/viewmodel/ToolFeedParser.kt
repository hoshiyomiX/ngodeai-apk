package id.ngodeai.viewmodel

import id.ngodeai.data.model.ToolFeedItem
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

/**
 * Parser feed eksekusi agent — sumber A: log `--debug` di stderr CLI.
 * Baris "agent tool executed: name=bash input=… output=… exit=…" diparse
 * jadi ToolFeedItem. Bukan kontrak stabil upstream → dilokalkan + fallback
 * baris mentah (tetap tampil walau format berubah).
 */
class ToolFeedParser {

    private val json = Json { ignoreUnknownKeys = true }

    /** Parse satu baris stderr → ToolFeedItem? (null bila bukan event tool). */
    fun parseLine(line: String): ToolFeedItem? {
        if (!line.contains("agent tool executed") && !line.contains("tool executed")) return null
        val name = extract(line, "name")
        val input = extract(line, "input")
        val output = extract(line, "output")
        val exit = extract(line, "exit")?.toIntOrNull()
        if (name == null && input == null && output == null) return null
        return ToolFeedItem(
            tool = name ?: "bash",
            command = firstLine(input ?: ""),
            output = output ?: "",
            exit = exit,
        )
    }

    /** Baris stderr apa pun → item fallback (untuk tampilan raw saat debug). */
    fun fallback(line: String): ToolFeedItem? {
        if (line.isBlank()) return null
        return ToolFeedItem(tool = "log", command = line.take(120), output = "")
    }

    fun parseAll(lines: List<String>): List<ToolFeedItem> =
        lines.mapNotNull { parseLine(it) }

    private fun extract(line: String, key: String): String? {
        val re = Regex("""$key=("([^"]*)"|(\S+))""")
        val m = re.find(line) ?: return null
        return m.groupValues[2].ifEmpty { m.groupValues[3] }
    }

    private fun firstLine(s: String) = s.lineSequence().firstOrNull()?.take(200) ?: ""
}
