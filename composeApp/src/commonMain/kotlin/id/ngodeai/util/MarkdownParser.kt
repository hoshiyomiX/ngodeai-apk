package id.ngodeai.util

/**
 * Parser markdown minimal (commonMain, port dari app.js v0.2):
 * heading/bold/italic/list/inline-code/fenced block. Golden-tested.
 * Menghasilkan list blok — dirender Compose di K2.
 */
sealed class MdBlock {
    data class Heading(val level: Int, val text: String) : MdBlock()
    data class Paragraph(val spans: List<MdSpan>) : MdBlock()
    data class CodeFence(val lang: String, val code: String) : MdBlock()
    data class ListItem(val spans: List<MdSpan>) : MdBlock()
}

sealed class MdSpan {
    data class Plain(val text: String) : MdSpan()
    data class Bold(val text: String) : MdSpan()
    data class Italic(val text: String) : MdSpan()
    data class Code(val text: String) : MdSpan()
}

object MarkdownParser {

    fun parse(src: String): List<MdBlock> {
        val blocks = mutableListOf<MdBlock>()
        val lines = src.replace("\r\n", "\n").split('\n')
        var i = 0
        val para = mutableListOf<String>()

        fun flushPara() {
            if (para.isNotEmpty()) {
                blocks.add(MdBlock.Paragraph(parseSpans(para.joinToString(" ").trim())))
                para.clear()
            }
        }

        while (i < lines.size) {
            val line = lines[i]
            val fence = Regex("^```(\\w*)\\s*$").find(line)
            if (fence != null) {
                flushPara()
                val lang = fence.groupValues[1]
                val body = StringBuilder()
                i++
                while (i < lines.size && !lines[i].startsWith("```")) {
                    body.appendLine(lines[i]); i++
                }
                blocks.add(MdBlock.CodeFence(lang, body.toString().trimEnd('\n')))
                i++; continue
            }
            val h = Regex("^(#{1,3})\\s+(.*)$").find(line)
            if (h != null) { flushPara(); blocks.add(MdBlock.Heading(h.groupValues[1].length, h.groupValues[2])); i++; continue }
            val li = Regex("^\\s*(?:[-*]|\\d+\\.)\\s+(.*)$").find(line)
            if (li != null) { flushPara(); blocks.add(MdBlock.ListItem(parseSpans(li.groupValues[1]))); i++; continue }
            if (line.isBlank()) { flushPara(); i++; continue }
            para.add(line); i++
        }
        flushPara()
        return blocks
    }

    /** Inline: **bold**, *italic*, `code` — proses code dulu agar tidak bentrok. */
    fun parseSpans(text: String): List<MdSpan> {
        val spans = mutableListOf<MdSpan>()
        val regex = Regex("`([^`]+)`|\\*\\*([^*\\n]+)\\*\\*|\\*([^*\\n]+)\\*")
        var last = 0
        for (m in regex.findAll(text)) {
            if (m.range.first > last) spans.add(MdSpan.Plain(text.substring(last, m.range.first)))
            val code = m.groupValues[1]
            val bold = m.groupValues[2]
            val italic = m.groupValues[3]
            when {
                code.isNotEmpty() -> spans.add(MdSpan.Code(code))
                bold.isNotEmpty() -> spans.add(MdSpan.Bold(bold))
                italic.isNotEmpty() -> spans.add(MdSpan.Italic(italic))
            }
            last = m.range.last + 1
        }
        if (last < text.length) spans.add(MdSpan.Plain(text.substring(last)))
        return spans.ifEmpty { listOf(MdSpan.Plain(text)) }
    }
}
