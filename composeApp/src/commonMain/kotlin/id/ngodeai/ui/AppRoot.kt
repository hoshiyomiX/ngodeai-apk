package id.ngodeai.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import id.ngodeai.data.ChatHttpApi
import id.ngodeai.data.SettingsRepository
import id.ngodeai.di.AppGraph
import id.ngodeai.viewmodel.ChatViewModel
import id.ngodeai.viewmodel.SettingsViewModel

/** Root app (K3): navigasi chat ⇄ settings sederhana (state-based). */
@Composable
fun AppRoot() {
    val scope = rememberCoroutineScope()
    val settingsRepo = remember { SettingsRepository(AppGraph.storage) }
    val chatApi = remember { ChatHttpApi(AppGraph.httpClient) }
    val chatVm = remember { ChatViewModel(settings = settingsRepo, chatApi = chatApi, scope = scope) }
    val settingsVm = remember { SettingsViewModel(settings = settingsRepo, chatApi = chatApi, scope = scope) }

    var screen by remember { mutableStateOf("chat") }
    when (screen) {
        "settings" -> SettingsScreen(settingsVm, onBack = { screen = "chat" })
        else -> ChatScreenWithSettings(chatVm, onOpenSettings = { screen = "settings" })
    }
}

@Composable
private fun ChatScreenWithSettings(vm: ChatViewModel, onOpenSettings: () -> Unit) {
    // K3: ChatScreen menerima aksi buka settings (ikon ⚙ di topbar)
    ChatScreen(vm, onOpenSettings)
}
