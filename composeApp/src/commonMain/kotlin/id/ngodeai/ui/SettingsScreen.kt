package id.ngodeai.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.ngodeai.data.model.NgodeSettings
import id.ngodeai.ui.components.StatusDot
import id.ngodeai.ui.theme.Accent
import id.ngodeai.ui.theme.Surface
import id.ngodeai.ui.theme.TextMuted
import id.ngodeai.viewmodel.SettingsViewModel

/** Layar pengaturan (v0.3.1): provider + model + projectDir + logcat tools. */
@Composable
fun SettingsScreen(vm: SettingsViewModel, onBack: () -> Unit) {
    val state by vm.state.collectAsState()
    val ping by vm.ping.collectAsState()
    val models by vm.models.collectAsState()
    val modelsError by vm.modelsError.collectAsState()
    val dumpResult by vm.dumpResult.collectAsState()
    val dumping by vm.dumping.collectAsState()

    var provider by remember(state.provider) { mutableStateOf(state.provider) }
    var ngodeaiKey by remember(state.provider) { mutableStateOf(state.ngodeaiApiKey) }
    var customKey by remember(state.provider) { mutableStateOf(state.customApiKey) }
    var customBase by remember(state.provider) { mutableStateOf(state.customBaseUrl) }
    var model by remember(state.provider) { mutableStateOf(state.model) }
    var projectDir by remember(state.provider) { mutableStateOf(state.projectDir) }
    var filter by remember { mutableStateOf("all") }

    LaunchedEffect(Unit) { vm.startPingLoop(); vm.reloadModels() }

    Column(
        Modifier
            .fillMaxSize()
            .background(Surface)
            .verticalScroll(rememberScrollState())
            .statusBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("←", modifier = Modifier.clickable { onBack() }.padding(end = 10.dp), fontSize = 20.sp)
            Text("Pengaturan", style = MaterialTheme.typography.titleMedium)
        }

        Text("Provider", fontSize = 12.sp, color = TextMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = { provider = "ngodeai" },
                colors = if (provider == "ngodeai") ButtonDefaults.outlinedButtonColors(contentColor = Accent) else ButtonDefaults.outlinedButtonColors(),
            ) { Text("ngodeai.net (utama)") }
            OutlinedButton(
                onClick = { provider = "custom" },
                colors = if (provider == "custom") ButtonDefaults.outlinedButtonColors(contentColor = Accent) else ButtonDefaults.outlinedButtonColors(),
            ) { Text("Lainnya…") }
        }

        if (provider == "ngodeai") {
            OutlinedTextField(
                value = ngodeaiKey,
                onValueChange = { ngodeaiKey = it },
                label = { Text("API Key ngodeai.net") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
        } else {
            OutlinedTextField(
                value = customBase,
                onValueChange = { customBase = it },
                label = { Text("Base URL (OpenAI-compatible)") },
                placeholder = { Text("https://host/v1") },
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = customKey,
                onValueChange = { customKey = it },
                label = { Text("API Key") },
                visualTransformation = PasswordVisualTransformation(),
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatusDot(ping?.ok)
            Text(
                when {
                    ping == null -> "belum diukur"
                    ping!!.ok -> "online · ${ping!!.ms} ms"
                    else -> "offline · ${ping!!.error ?: "?"}"
                },
                fontSize = 12.sp,
                color = TextMuted,
            )
            OutlinedButton(onClick = { vm.pingOnce() }) { Text("uji") }
        }

        Text("Model", fontSize = 12.sp, color = TextMuted)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("all" to "Semua", "free" to "Free", "paid" to "Paid").forEach { (key, label) ->
                OutlinedButton(
                    onClick = { filter = key },
                    colors = if (filter == key) ButtonDefaults.outlinedButtonColors(contentColor = Accent) else ButtonDefaults.outlinedButtonColors(),
                ) { Text(label) }
            }
            OutlinedButton(onClick = { vm.reloadModels() }) { Text("⟳") }
        }

        val visible = models.filter {
            when (filter) { "free" -> it.free; "paid" -> !it.free; else -> true }
        }
        if (modelsError != null) {
            Text("Galat: $modelsError", color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
        }
        if (visible.isEmpty()) {
            Text("belum ada model dimuat", color = TextMuted, fontSize = 12.sp)
        } else {
            Column {
                for (m in visible.take(30)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { model = m.id }
                            .padding(vertical = 4.dp),
                    ) {
                        StatusDot(if (model == m.id) true else null)
                        Spacer(Modifier.width(8.dp))
                        Text(m.name, fontSize = 13.sp, modifier = Modifier.weight(1f))
                        Text(if (m.free) "free" else "$${m.costIn}/M", fontSize = 11.sp, color = TextMuted)
                    }
                }
            }
        }
        Text("terpilih: $model", fontSize = 11.sp, color = TextMuted)

        OutlinedTextField(
            value = projectDir,
            onValueChange = { projectDir = it },
            label = { Text("Folder proyek di perangkat") },
            modifier = Modifier.fillMaxWidth(),
        )

        // ---------- Diagnostik (v0.3.1) ----------
        Text("Diagnostik", fontSize = 12.sp, color = TextMuted)
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    "Log app dicatat sejak aplikasi dibuka (buffer memori). Dump manual atau saat crash ditulis ke /sdcard/ngoding-logcat.txt",
                    fontSize = 11.sp, color = TextMuted,
                )
                Button(
                    onClick = { vm.dumpLogcatNow() },
                    enabled = !dumping,
                    modifier = Modifier.fillMaxWidth(),
                ) { Text(if (dumping) "menulis…" else "Dump logcat sekarang") }
                if (dumpResult != null) {
                    Text(dumpResult!!, fontSize = 11.sp, color = if (dumpResult!!.startsWith("tersimpan")) Accent else MaterialTheme.colorScheme.error)
                }
            }
        }

        Button(
            onClick = {
                vm.save(
                    NgodeSettings(
                        provider = provider,
                        model = model,
                        projectDir = projectDir.ifBlank { "/sdcard" },
                        ngodeaiApiKey = ngodeaiKey.trim(),
                        customApiKey = customKey.trim(),
                        customBaseUrl = customBase.trim(),
                    )
                )
                onBack()
            },
            modifier = Modifier.fillMaxWidth(),
        ) { Text("Simpan") }
    }
}
