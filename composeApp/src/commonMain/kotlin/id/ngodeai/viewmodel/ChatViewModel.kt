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
 * Chat VM (v0.4/K5): engine router.
 *  - ChatEngineHttp: instan (pra-bootstrap), tidak punya akses folder proyek.
 *  - ChatEngineProot: agentic (CLI di proot), feed tool-call.
 * Router: pakai proot bila runtime terpasang & modeAgent aktif; fallback HTTP.
 */
class ChatViewModel(
    private val settings: SettingsRepository,
    private val chatApi: ChatHttpApi,
    private val prootEngine: suspend (prompt: String, projectDir: String, s: id.ngodeai.data.model.NgodeSettings, onFeed: (ToolFeedItem) -> Unit) -> Pair<String, List<ToolFeedItem>>,
    private val isRuntimeReady: () -> Boolean,
    private val cancelProot: () -> Unit,
    private val scope: CoroutineScope,
) {

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy

    private val _liveFeed = MutableStateFlow<List<ToolFeedItem>>(emptyList())
    val liveFeed: StateFlow<List<ToolFeedItem>> = _liveFeed

    private val _agentMode = MutableStateFlow(true) // default: agent bila runtime siap
    val agentMode: StateFlow<Boolean> = _agentMode

    private var job: Job? = null

    fun toggleAgentMode() { _agentMode.value = !_agentMode.value }

    fun send(prompt: String) {
        val text = prompt.trim()
        if (text.isEmpty() || _busy.value) return
        val s = settings.load()

        val base = _messages.value
        _messages.value = base + ChatMessage(role = "user", content = text) +
            ChatMessage(role = "assistant", content = "mengetik…")
        _liveFeed.value = emptyList()
        _busy.value = true

        val useProot = _agentMode.value && isRuntimeReady()
        job = scope.launch {
            val t0 = nowMs()
            try {
                if (useProot) {
                    val (answer, feed) = prootEngine(text, s.projectDir, s) { item ->
                        _liveFeed.value = _liveFeed.value + item
                    }
                    val ms = nowMs() - t0
                    replaceLast(ChatMessage(role = "assistant", content = answer, ms = ms, chars = answer.length, feed = feed))
                } else {
                    val history = base
                        .filter { it.role == "user" || it.role == "assistant" }
                        .filter { it.content != "mengetik…" }
                        .map { it.role to it.content }
                    val (answer, ms) = chatApi.chat(s, text, history)
                    replaceLast(ChatMessage(role = "assistant", content = answer, ms = ms, chars = answer.length))
                }
            } catch (e: Exception) {
                replaceLast(ChatMessage(role = "error", content = e.message ?: "galat tak diketahui"))
            } finally {
                _busy.value = false
            }
        }
    }

    fun cancel() {
        cancelProot()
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
