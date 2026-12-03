package id.ngodeai.viewmodel

import id.ngodeai.data.ChatHttpApi
import id.ngodeai.data.SettingsRepository
import id.ngodeai.data.model.ChatMessage
import id.ngodeai.data.model.ToolFeedItem
import id.ngodeai.storage.nowMs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/**
 * State chat (v0.4): kirim via HTTP instan (K2) — router ke ProotCliEngine
 * menyusul K5. Feed tool-call (v4) ditampilkan di bubble assistant.
 */
class ChatViewModel(
    private val settings: SettingsRepository,
    private val chatApi: ChatHttpApi,
    private val scope: CoroutineScope,
) {

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    /** Feed tool-call untuk bubble yang sedang berjalan (by index). */
    private val _liveFeed = MutableStateFlow<List<ToolFeedItem>>(emptyList())
    val liveFeed: StateFlow<List<ToolFeedItem>> = _liveFeed

    private var job: Job? = null

    fun send(prompt: String) {
        val text = prompt.trim()
        if (text.isEmpty() || _busy.value) return
        val s = settings.load()

        val base = _messages.value
        _messages.value = base + ChatMessage(role = "user", content = text) +
            ChatMessage(role = "assistant", content = "mengetik…")
        _liveFeed.value = emptyList()
        _busy.value = true

        job = scope.launch {
            val t0 = nowMs()
            try {
                val history = base
                    .filter { it.role == "user" || it.role == "assistant" }
                    .filter { it.content != "mengetik…" }
                    .map { it.role to it.content }
                val (answer, ms) = chatApi.chat(s, text, history)
                replaceLast(ChatMessage(role = "assistant", content = answer, ms = ms, chars = answer.length))
            } catch (e: Exception) {
                replaceLast(ChatMessage(role = "error", content = e.message ?: "galat tak diketahui"))
            } finally {
                _busy.value = false
            }
        }
    }

    fun cancel() {
        job?.cancel()
        job = null
        if (_busy.value) {
            replaceLast(ChatMessage(role = "error", content = "(dihentikan)"))
            _busy.value = false
        }
    }

    fun clear() { _messages.value = emptyList(); _liveFeed.value = emptyList() }

    fun askAboutOutput(output: String) {
        send("Ringkas hasil berikut dan jelaskan apa yang terjadi:\n```\n" + output.take(1500) + "\n```")
    }

    private fun replaceLast(msg: ChatMessage) {
        val cur = _messages.value.toMutableList()
        if (cur.isNotEmpty()) cur[cur.size - 1] = msg else cur.add(msg)
        _messages.value = cur
    }
}
