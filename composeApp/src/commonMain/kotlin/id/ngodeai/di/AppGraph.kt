package id.ngodeai.di

import id.ngodeai.viewmodel.ChatViewModel
import id.ngodeai.viewmodel.SettingsViewModel
import kotlinx.coroutines.CoroutineScope

/** Service locator (expect); actual per-platform menyediakan engine & storage. */
expect object AppGraph {
    fun init(context: Any?)
    fun chatViewModel(scope: CoroutineScope): ChatViewModel
    fun settingsViewModel(scope: CoroutineScope): SettingsViewModel
    val platformName: String
}
