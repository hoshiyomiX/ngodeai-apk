package id.ngodeai.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import id.ngodeai.ui.theme.Accent2
import id.ngodeai.ui.theme.Danger
import id.ngodeai.ui.theme.TextMuted

/** Dot status: hijau=OK, merah=gagal, abu=tidak diketahui. */
@Composable
fun StatusDot(ok: Boolean?, size: Dp = 8.dp) {
    val color = when (ok) {
        true -> Accent2
        false -> Danger
        null -> TextMuted
    }
    Box(Modifier.size(size).background(color, CircleShape))
}
