package com.oro.ai

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
private fun Section(title: String, content: @Composable () -> Unit) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(title, color = Gold, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            content()
        }
    }
}

@Composable
private fun SecretField(label: String, value: String, onChange: (String) -> Unit) {
    var show by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value, onValueChange = onChange, label = { Text(label) }, singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { show = !show }) {
                Icon(if (show) Icons.Filled.VisibilityOff else Icons.Filled.Visibility, contentDescription = "Show/Hide")
            }
        }
    )
}

@Composable
fun SettingsScreen(vm: OroViewModel) {
    val p = vm.prefs
    val ctx = LocalContext.current
    var orKey by remember { mutableStateOf(p.orKey) }
    var orModel by remember { mutableStateOf(p.orModel) }
    var orFb by remember { mutableStateOf(p.orFallback) }
    var maxTok by remember { mutableStateOf(p.maxTokens.toString()) }
    var temp by remember { mutableFloatStateOf(p.temperature) }
    var stream by remember { mutableStateOf(p.streaming) }
    var sys by remember { mutableStateOf(p.systemPrompt) }
    var polKey by remember { mutableStateOf(p.polKey) }
    var polModel by remember { mutableStateOf(p.polModel) }
    var elKey by remember { mutableStateOf(p.elKey) }
    var elVoice by remember { mutableStateOf(p.elVoice) }
    var elOn by remember { mutableStateOf(p.elEnabled) }
    var stt by remember { mutableStateOf(p.sttLang) }
    val orStatus by vm.orStatus.collectAsState()

    val micPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.notice.value = if (it) "Microphone permission পাওয়া গেছে" else "Microphone permission দেওয়া হয়নি"
    }
    val contactPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.notice.value = if (it) "Contacts permission পাওয়া গেছে" else "Contacts permission দেওয়া হয়নি"
    }
    val notifPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        vm.notice.value = if (it) "Notification permission পাওয়া গেছে" else "Notification permission দেওয়া হয়নি"
    }

    fun saveOr() {
        p.orKey = orKey.trim()
        p.orModel = orModel.trim()
        p.orFallback = orFb.trim()
        p.maxTokens = (maxTok.toIntOrNull() ?: 1024).coerceIn(64, 8192)
        p.temperature = temp
        p.streaming = stream
        p.systemPrompt = sys.ifBlank { DEFAULT_SYSTEM }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Settings", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)

        Section("OpenRouter (Text AI)") {
            Text(
                if (p.orKey.isBlank()) "Status: API key নেই" else "Status: key সেভ আছে • model: ${p.orModel}",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SecretField("API key (openrouter.ai/keys)", orKey) { orKey = it }
            OutlinedTextField(orModel, { orModel = it }, Modifier.fillMaxWidth(), label = { Text("Model ID (যেমন openai/gpt-4o-mini)") }, singleLine = true)
            OutlinedTextField(orFb, { orFb = it }, Modifier.fillMaxWidth(), label = { Text("Fallback model (ঐচ্ছিক)") }, singleLine = true)
            OutlinedTextField(
                maxTok, { maxTok = it.filter { c -> c.isDigit() }.take(5) }, Modifier.fillMaxWidth(),
                label = { Text("Max tokens") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
            )
            Text("Temperature: ${"%.1f".format(temp)}", fontSize = 13.sp)
            Slider(value = temp, onValueChange = { temp = it }, valueRange = 0f..2f)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = stream, onCheckedChange = { stream = it })
                Text("  Streaming", fontSize = 14.sp)
            }
            OutlinedTextField(sys, { sys = it }, Modifier.fillMaxWidth(), label = { Text("System instruction") }, minLines = 3)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { saveOr(); vm.notice.value = "সেভ হয়েছে" }) { Text("Save") }
                OutlinedButton(onClick = { saveOr(); vm.testOpenRouter() }) { Text("Test") }
                OutlinedButton(onClick = { p.orKey = ""; orKey = ""; vm.notice.value = "Key মুছে ফেলা হয়েছে" }) { Text("Remove key") }
            }
            if (orStatus.isNotBlank()) Text(orStatus, fontSize = 13.sp)
        }

        Section("Pollinations (Image AI)") {
            Text(
                "Key দরকার হলে enter.pollinations.ai থেকে নিন। Key ছাড়া কাজ না করলে এখানে বসান।",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            SecretField("API key", polKey) { polKey = it }
            OutlinedTextField(polModel, { polModel = it }, Modifier.fillMaxWidth(), label = { Text("Image model (যেমন flux)") }, singleLine = true)
            Button(onClick = { p.polKey = polKey.trim(); p.polModel = polModel.trim().ifBlank { "flux" }; vm.notice.value = "সেভ হয়েছে" }) { Text("Save") }
        }

        Section("Voice") {
            Text("Voice input ভাষা", fontSize = 13.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(selected = stt == "bn-BD", onClick = { stt = "bn-BD"; p.sttLang = "bn-BD" }, label = { Text("বাংলা") })
                FilterChip(selected = stt == "en-US", onClick = { stt = "en-US"; p.sttLang = "en-US" }, label = { Text("English") })
            }
            Text("ElevenLabs (ঐচ্ছিক, না দিলে Android voice)", fontSize = 13.sp)
            SecretField("ElevenLabs API key", elKey) { elKey = it }
            OutlinedTextField(elVoice, { elVoice = it }, Modifier.fillMaxWidth(), label = { Text("Voice ID") }, singleLine = true)
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(checked = elOn, onCheckedChange = { elOn = it })
                Text("  ElevenLabs ব্যবহার করো", fontSize = 14.sp)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    p.elKey = elKey.trim(); p.elVoice = elVoice.trim(); p.elEnabled = elOn
                    vm.notice.value = "সেভ হয়েছে"
                }) { Text("Save") }
                OutlinedButton(onClick = {
                    p.elKey = elKey.trim(); p.elVoice = elVoice.trim(); p.elEnabled = elOn
                    vm.speak("হ্যালো, আমি ORO AI। Voice test.")
                }) { Text("Test voice") }
            }
        }

        Section("Permissions") {
            Text("দরকার মতো অনুমতি দিন:", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED) vm.notice.value = "Mic আগেই দেওয়া আছে"
                    else micPerm.launch(Manifest.permission.RECORD_AUDIO)
                }) { Text("Mic") }
                OutlinedButton(onClick = {
                    if (ctx.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED) vm.notice.value = "Contacts আগেই দেওয়া আছে"
                    else contactPerm.launch(Manifest.permission.READ_CONTACTS)
                }) { Text("Contacts") }
                OutlinedButton(onClick = {
                    if (Build.VERSION.SDK_INT < 33 || ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) vm.notice.value = "Notification আগেই দেওয়া আছে"
                    else notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                }) { Text("Notify") }
            }
        }
    }
}
