package id.ngodeai.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import id.ngodeai.di.AppGraph
import id.ngodeai.storage.SettingsRepository
import id.ngodeai.viewmodel.ChatViewModel

/** Root app — nav penuh menyusul di K3; saat ini chat langsung. */
@Composable
fun AppRoot() {
    val vm = remember {
        ChatViewModel(AppGraph.httpEngine, SettingsRepository(AppGraph.storage))
    }
    ChatScreen(vm)
}
