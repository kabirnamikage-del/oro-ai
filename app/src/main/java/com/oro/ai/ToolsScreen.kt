package com.oro.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
private fun AddRow(hint: String, onAdd: (String) -> Unit) {
    var t by remember { mutableStateOf("") }
    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
        OutlinedTextField(value = t, onValueChange = { t = it }, modifier = Modifier.weight(1f), label = { Text(hint) })
        IconButton(onClick = { onAdd(t); t = "" }) { Icon(Icons.Filled.Add, contentDescription = "Add", tint = Gold) }
    }
}

@Composable
fun ToolsScreen(vm: OroViewModel) {
    var tab by rememberSaveable { mutableStateOf(0) }
    val titles = listOf("Tasks", "Notes", "Memory", "Reminders")
    Column(Modifier.fillMaxSize()) {
        Text("Tools", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(16.dp, 8.dp))
        ScrollableTabRow(selectedTabIndex = tab, edgePadding = 8.dp) {
            titles.forEachIndexed { i, t -> Tab(selected = tab == i, onClick = { tab = i }, text = { Text(t) }) }
        }
        when (tab) {
            0 -> TasksTab(vm)
            1 -> NotesTab(vm)
            2 -> MemoryTab(vm)
            else -> RemindersTab(vm)
        }
    }
}

@Composable
private fun TasksTab(vm: OroViewModel) {
    val list by vm.tasks.collectAsState()
    Column {
        AddRow("নতুন টাস্ক") { vm.addTask(it) }
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) {
            items(list, key = { it.id }) { t ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = t.done, onCheckedChange = { vm.toggleTask(t.id) })
                    Text(
                        t.text, modifier = Modifier.weight(1f),
                        textDecoration = if (t.done) TextDecoration.LineThrough else null,
                        color = if (t.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(onClick = { vm.deleteTask(t.id) }) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun NotesTab(vm: OroViewModel) {
    val list by vm.notes.collectAsState()
    Column {
        AddRow("নতুন নোট") { vm.addNote(it) }
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(list, key = { it.id }) { n ->
                Card {
                    Row(Modifier.fillMaxWidth().padding(start = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(n.text, modifier = Modifier.weight(1f))
                        IconButton(onClick = { vm.deleteNote(n.id) }) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
                    }
                }
            }
        }
    }
}

@Composable
private fun MemoryTab(vm: OroViewModel) {
    val list by vm.memory.collectAsState()
    Column {
        Text(
            "ORO আপনার সম্পর্কে এই তথ্যগুলো মনে রাখে এবং প্রতিটি চ্যাটে ব্যবহার করে।",
            fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
        )
        AddRow("যেমন: আমার নাম রাহিম") { vm.addMemory(it) }
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) {
            items(list, key = { it.id }) { m ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(m.text, modifier = Modifier.weight(1f).padding(vertical = 8.dp))
                    IconButton(onClick = { vm.deleteMemory(m.id) }) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
                }
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun RemindersTab(vm: OroViewModel) {
    val list by vm.reminders.collectAsState()
    var text by remember { mutableStateOf("") }
    var mins by remember { mutableStateOf("10") }
    val fmt = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
    Column {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(value = text, onValueChange = { text = it }, modifier = Modifier.fillMaxWidth(), label = { Text("কী মনে করাবো?") })
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = mins, onValueChange = { mins = it.filter { c -> c.isDigit() }.take(5) },
                    modifier = Modifier.width(120.dp), label = { Text("মিনিট পরে") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )
                Button(onClick = {
                    vm.notice.value = vm.addReminder(text, mins.toLongOrNull() ?: 10L)
                    text = ""
                }) { Text("সেট করো") }
            }
            Text(
                "Notification দেখাতে Settings থেকে Notification permission দিন। ফোন রিস্টার্ট হলে রিমাইন্ডার মুছে যেতে পারে।",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp)) {
            items(list, key = { it.id }) { r ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                        Text(r.text)
                        Text(fmt.format(Date(r.at)), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = { vm.deleteReminder(r) }) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
                }
                HorizontalDivider()
            }
        }
    }
}
