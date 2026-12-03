package id.ngodeai.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import id.ngodeai.di.AppGraph
import id.ngodeai.viewmodel.ChatViewModel
import id.ngodeai.viewmodel.SettingsViewModel

/** Root app (K5): engine router via AppGraph (expect) — actual androidMain. */
@Composable
fun AppRoot() {
    val scope = rememberCoroutineScope()
    val chatVm = remember { AppGraph.chatViewModel(scope) }
    val settingsVm = remember { AppGraph.settingsViewModel(scope) }

    var screen by remember { mutableStateOf("chat") }
    when (screen) {
        "settings" -> SettingsScreen(settingsVm, onBack = { screen = "chat" })
        else -> ChatScreen(chatVm, onOpenSettings = { screen = "settings" })
    }
}
