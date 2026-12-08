package com.oro.ai

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun ChatScreen(vm: OroViewModel) {
    val ctx = LocalContext.current
    val msgs by vm.messages.collectAsState()
    val busy by vm.busy.collectAsState()
    val pending by vm.pending.collectAsState()
    val listening by vm.listening.collectAsState()
    val auto by vm.autoSpeak.collectAsState()
    var input by remember { mutableStateOf("") }
    val listState = rememberLazyListState()

    LaunchedEffect(msgs.size, msgs.lastOrNull()?.text?.length) {
        if (msgs.isNotEmpty()) listState.scrollToItem(msgs.size - 1)
    }

    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        if (ok) vm.startListening { input = it } else vm.notice.value = "Microphone permission দরকার"
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(Modifier.weight(1f)) {
                Text("ORO AI", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text(vm.prefs.orModel, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
            Text("🔊", fontSize = 14.sp)
            Switch(checked = auto, onCheckedChange = { vm.setAutoSpeak(it) }, modifier = Modifier.padding(horizontal = 4.dp))
            IconButton(onClick = { vm.clearChat() }) { Icon(Icons.Filled.Delete, contentDescription = "Clear chat") }
        }

        if (msgs.isEmpty()) {
            Column(Modifier.weight(1f).fillMaxWidth().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                Text("আমি ORO AI। কী করতে পারি?", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Text(
                    "বাংলা, Banglish বা English-এ লিখুন বা মাইক চাপুন।\nউদাহরণ: \"YouTube খোলো\", \"আমাকে ১০ মিনিট পর মনে করাও\"",
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp)
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(msgs, key = { it.id }) { m -> Bubble(m, onSpeak = { vm.speak(it) }) }
            }
        }

        pending?.let { a ->
            Card(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(Modifier.padding(12.dp)) {
                    Text("অনুমতি দেবেন?", fontWeight = FontWeight.Bold)
                    Text(PhoneActions.describe(a), modifier = Modifier.padding(vertical = 6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.approve() }) { Text("হ্যাঁ, করো") }
                        OutlinedButton(onClick = { vm.reject() }) { Text("বাতিল") }
                    }
                }
            }
        }

        if (listening) {
            Text("🎙 শুনছি... বলুন", color = Cyan, modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp))
        }

        Row(
            Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    if (listening) {
                        vm.stopListening()
                    } else if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) {
                        vm.startListening { input = it }
                    } else {
                        micPerm.launch(Manifest.permission.RECORD_AUDIO)
                    }
                },
                colors = IconButtonDefaults.iconButtonColors(contentColor = if (listening) MaterialTheme.colorScheme.error else Cyan)
            ) { Icon(Icons.Filled.Mic, contentDescription = "Mic") }

            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("মেসেজ লিখুন...") },
                maxLines = 4
            )

            if (busy) {
                IconButton(onClick = { vm.stopChat() }) { Icon(Icons.Filled.Stop, contentDescription = "Stop", tint = MaterialTheme.colorScheme.error) }
            } else {
                IconButton(
                    onClick = { vm.send(input); input = "" },
                    colors = IconButtonDefaults.iconButtonColors(contentColor = Gold)
                ) { Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send") }
            }
        }
    }
}

@Composable
private fun Bubble(m: ChatMsg, onSpeak: (String) -> Unit) {
    if (m.isSystem) {
        Text(
            m.text,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 13.sp,
            fontStyle = FontStyle.Italic
        )
        return
    }
    val mine = m.role == "user"
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.widthIn(max = 320.dp)
        ) {
            Column(Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                SelectionContainer { Text(m.text.ifEmpty { "…" }, fontSize = 15.sp) }
                if (!mine && m.text.isNotBlank()) {
                    IconButton(onClick = { onSpeak(m.text) }, modifier = Modifier.size(28.dp)) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = "Speak", modifier = Modifier.size(18.dp), tint = Cyan)
                    }
                }
            }
        }
    }
}
