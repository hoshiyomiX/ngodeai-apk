package id.ngodeai.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import id.ngodeai.ui.theme.NgodeAiTheme

/** Placeholder K1 — diganti AppNav penuh di K2 (chat) / K3 (settings) / K4 (feed). */
@Composable
fun AppRoot() {
    NgodeAiTheme {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(">_ NgodeAI", style = MaterialTheme.typography.headlineMedium)
            Text("v0.3.0-K1 fondasi KMP", style = MaterialTheme.typography.bodySmall)
        }
    }
}
