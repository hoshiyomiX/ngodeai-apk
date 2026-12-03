package id.ngodeai.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.graphics.Color
import id.ngodeai.util.MdSpan

/** Render inline spans (bold/italic/code) sebagai AnnotatedString. */
@Composable
fun SpannedText(spans: List<MdSpan>) {
    val styled = buildAnnotatedString {
        for (s in spans) {
            when (s) {
                is MdSpan.Plain -> append(s.text)
                is MdSpan.Bold -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(s.text) }
                is MdSpan.Italic -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) { append(s.text) }
                is MdSpan.Code -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace, background = Color(0xFF0D1117))) { append(s.text) }
            }
        }
    }
    Text(styled, style = MaterialTheme.typography.bodyMedium)
}
