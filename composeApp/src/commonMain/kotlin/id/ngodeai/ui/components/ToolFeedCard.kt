package id.ngodeai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.ngodeai.ui.theme.Accent
import id.ngodeai.ui.theme.Surface2
import id.ngodeai.ui.theme.TextMuted

/**
 * Feed eksekusi agent di dalam chat (v0.4 diisi real; K2 siapkan komponen):
 * collapsible, mono, tombol salin, badge exit, aksi "tanya hasil ke chat".
 */
@Composable
fun ToolFeedCard(
    command: String,
    output: String,
    exit: Int? = null,
    onAskAboutOutput: (String) -> Unit = {},
) {
    var expanded by remember { mutableStateOf(false) }
    val clipboard = LocalClipboardManager.current

    Surface(
        color = Surface2,
        shape = RoundedCornerShape(8.dp),
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            ) {
                Text("▸" , color = TextMuted, fontSize = 12.sp)
                Spacer(Modifier.width(6.dp))
                Text(
                    "$ ".repeat(0) + command,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    maxLines = if (expanded) 8 else 1,
                    modifier = Modifier.weight(1f),
                )
                if (exit != null) {
                    Text(
                        "exit $exit",
                        color = if (exit == 0) Accent else MaterialTheme.colorScheme.error,
                        fontSize = 11.sp,
                    )
                }
            }
            if (expanded) {
                val vscroll = rememberScrollState()
                Box(
                    Modifier
                        .heightIn(max = 220.dp)
                        .fillMaxWidth()
                        .verticalScroll(vscroll)
                        .padding(horizontal = 10.dp)
                ) {
                    Text(
                        output.ifBlank { "(tanpa keluaran)" },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                    )
                }
                Row {
                    TextButton(onClick = { clipboard.setText(AnnotatedString(output)) }) {
                        Text("salin", fontSize = 11.sp)
                    }
                    TextButton(onClick = { onAskAboutOutput(output) }) {
                        Text("tanya hasil ke chat", fontSize = 11.sp)
                    }
                }
            }
        }
    }
}
