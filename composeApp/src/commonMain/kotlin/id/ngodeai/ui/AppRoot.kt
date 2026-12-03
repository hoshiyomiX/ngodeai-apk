package id.ngodeai.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import id.ngodeai.data.ChatHttpApi
import id.ngodeai.data.SettingsRepository
import id.ngodeai.di.AppGraph
import id.ngodeai.viewmodel.ChatViewModel

/** Root app (K2): chat langsung; nav penuh di K3. */
@Composable
fun AppRoot() {
    val scope = rememberCoroutineScope()
    val vm = remember {
        ChatViewModel(
            settings = SettingsRepository(AppGraph.storage),
            chatApi = ChatHttpApi(AppGraph.httpClient),
            scope = scope,
        )
    }
    ChatScreen(vm)
}
