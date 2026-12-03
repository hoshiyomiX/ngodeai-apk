package id.ngodeai.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import id.ngodeai.data.model.ChatMessage
import id.ngodeai.ui.components.MarkdownView
import id.ngodeai.ui.theme.Accent
import id.ngodeai.ui.theme.Danger
import id.ngodeai.ui.theme.Surface
import id.ngodeai.ui.theme.Surface2
import id.ngodeai.ui.theme.TextMuted
import id.ngodeai.viewmodel.ChatViewModel

/** Layar chat (K2): bubbles, pending, error, markdown, speed foot. */
@Composable
fun ChatScreen(vm: ChatViewModel, onOpenSettings: () -> Unit = {}) {
    val messages by vm.messages.collectAsState()
    val busy by vm.busy.collectAsState()
    val listState = rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) listState.animateScrollToItem(messages.size - 1)
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        // topbar
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(">_ NgodeAI", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.width(8.dp))
            Text("⚙", modifier = Modifier.clickable { onOpenSettings() }, fontSize = 18.sp)
            Spacer(Modifier.width(8.dp))
            Text(
                if (busy) "menjalankan…" else "siap",
                color = TextMuted,
                fontSize = 12.sp,
            )
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (messages.isEmpty()) {
                items(listOf("welcome")) { _ ->
                    Column {
                        Text("NgodeAI", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Asisten coding di Ubuntu proot — tanpa root.",
                            color = TextMuted,
                            fontSize = 13.sp,
                        )
                    }
                }
            }
            items(messages) { msg -> MessageBubble(msg) }
        }

        Composer(
            busy = busy,
            onSend = { vm.send(it) },
            onCancel = { vm.cancel() },
        )
    }
}

@Composable
private fun MessageBubble(msg: ChatMessage) {
    val isUser = msg.role == "user"
    val isError = msg.role == "error"
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = if (isUser) Surface2 else Surface,
            shape = RoundedCornerShape(12.dp),
            border = androidx.compose.foundation.BorderStroke(
                1.dp,
                if (isError) Danger else MaterialTheme.colorScheme.outline,
            ),
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Column(Modifier.padding(10.dp)) {
                if (msg.content == "mengetik…" && !isUser) {
                    Text("mengetik…", color = TextMuted)
                } else {
                    MarkdownView(msg.content)
                }
                if (!isUser && msg.ms > 0) {
                    val secs = msg.ms / 1000.0
                    val cps = if (secs > 0) msg.chars / secs else 0.0
                    Text(
                        "⏱ %.1f s · %.1f ch/s".format(secs, cps),
                        color = TextMuted,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun Composer(busy: Boolean, onSend: (String) -> Unit, onCancel: () -> Unit) {
    var text by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf("") }
    Surface(color = Surface, modifier = Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(10.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            if (busy) {
                androidx.compose.material3.Button(
                    onClick = onCancel,
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                        containerColor = Danger,
                    ),
                ) { Text("■") }
                Spacer(Modifier.width(8.dp))
            }
            androidx.compose.material3.OutlinedTextField(
                value = text,
                onValueChange = { text = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Tanya apa saja soal coding…", color = TextMuted) },
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
            )
            Spacer(Modifier.width(8.dp))
            androidx.compose.material3.Button(
                onClick = { onSend(text); text = "" },
                enabled = !busy && text.isNotBlank(),
            ) { Text("➤") }
        }
    }
}
