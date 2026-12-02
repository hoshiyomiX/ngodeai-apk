package id.ngodeai.viewmodel

import id.ngodeai.data.ChatHttpApi
import id.ngodeai.data.SettingsRepository
import id.ngodeai.data.model.ChatMessage
import id.ngodeai.storage.nowMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * State chat: daftar pesan + status kirim. Chat instan via HTTP
 * (pra-bootstrap proot). Eksekusi via proot menyusul K5 (engine router).
 */
class ChatViewModel(
    private val settings: SettingsRepository,
    private val chatApi: ChatHttpApi,
    private val scope: CoroutineScope,
) {

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private var job: Job? = null

    fun send(prompt: String) {
        val text = prompt.trim()
        if (text.isEmpty() || _busy.value) return

        _messages.value = _messages.value + ChatMessage(role = "user", content = text)
        val pending = ChatMessage(role = "assistant", content = "mengetik…")
        _messages.value = _messages.value + pending
        _busy.value = true

        job = scope.launch {
            val s = settings.load()
            try {
                val (content, ms) = chatApi.chat(s, text)
                _messages.value = _messages.value.dropLast(1) + ChatMessage(
                    role = "assistant",
                    content = content.ifBlank { "(tanpa keluaran)" },
                    ms = ms,
                    chars = content.length,
                )
            } catch (e: Exception) {
                _messages.value = _messages.value.dropLast(1) + ChatMessage(
                    role = "error",
                    content = e.message ?: "gagal",
                )
            } finally {
                _busy.value = false
            }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        _busy.value = false
        val last = _messages.value.lastOrNull()
        if (last?.role == "assistant" && last.content == "mengetik…") {
            _messages.value = _messages.value.dropLast(1) +
                ChatMessage(role = "assistant", content = "_(dihentikan)_")
        }
    }

    fun clear() {
        job?.cancel()
        _messages.value = emptyList()
        _busy.value = false
    }

    fun speedOf(m: ChatMessage): String {
        if (m.ms <= 0) return ""
        val secs = m.ms / 1000.0
        val cps = if (secs > 0) m.chars / secs else 0.0
        return "⏱ %.1f s · %.1f ch/s".format(secs, cps)
    }
}
