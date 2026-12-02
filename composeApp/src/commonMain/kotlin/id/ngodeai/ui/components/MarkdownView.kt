package id.ngodeai.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.ngodeai.util.MdBlock
import id.ngodeai.util.MdSpan
import id.ngodeai.util.MarkdownParser

/** Render hasil MarkdownParser → Compose (heading/paragraf/list/code). */
@Composable
fun MarkdownView(source: String) {
    val blocks = MarkdownParser.parse(source)
    Column {
        for (b in blocks) {
            when (b) {
                is MdBlock.Heading -> Text(
                    b.text,
                    fontSize = when (b.level) { 1 -> 20.sp; 2 -> 17.sp; else -> 15.sp },
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 6.dp, bottom = 2.dp),
                )
                is MdBlock.Paragraph -> SpannedText(b.spans)
                is MdBlock.ListItem -> Row0 {
                    Text("•  ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    SpannedText(b.spans)
                }
                is MdBlock.CodeFence -> CodeBlock(b.lang, b.code)
            }
        }
    }
}

@Composable
private fun Row0(content: @Composable () -> Unit) {
    androidx.compose.foundation.layout.Row {
        content()
    }
}

@Composable
fun SpannedText(spans: List<MdSpan>) {
    // sederhana: gabung dengan Text terpisah dalam Row flow; bold/italic/code
    androidx.compose.foundation.layout.FlowRowCompat.SpansRow(spans)
}
