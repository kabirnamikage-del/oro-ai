package com.oro.ai

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private data class Feature(val name: String, val status: String, val note: String)

private val features = listOf(
    Feature("App launch, navigation, UI", "Implemented", "ফোনে এখনো পরীক্ষা করা হয়নি"),
    Feature("OpenRouter chat + streaming", "Requires API key", "Settings > Test দিয়ে যাচাই করুন"),
    Feature("Model পরিবর্তন + fallback", "Implemented", "Fallback হলে চ্যাটে জানানো হয়"),
    Feature("Bengali / Banglish / English", "Implemented", "নির্ভর করে নির্বাচিত model-এর উপর"),
    Feature("Pollinations ছবি তৈরি", "Requires API key", "Key লাগলে Settings-এ দিন"),
    Feature("ছবি Save / Share / History", "Implemented", "Save হয় Pictures/ORO ফোল্ডারে"),
    Feature("Prompt enhancement", "Requires API key", "OpenRouter key লাগে"),
    Feature("Android TTS (কথা বলা)", "Partially supported", "বাংলা voice ফোনে ইনস্টল থাকতে হবে"),
    Feature("ElevenLabs voice", "Requires API key", "Key + Voice ID লাগে"),
    Feature("Voice input (বাংলা/English)", "Requires permission", "Mic permission + ইন্টারনেট"),
    Feature("অ্যাপ খোলা, YouTube, Web", "Implemented", "প্রতিবার আপনার অনুমতি লাগে"),
    Feature("WhatsApp, Gmail, Dialer", "Implemented", "Send/Call বাটন আপনি চাপবেন"),
    Feature("Contacts থেকে নাম খোঁজা", "Requires permission", "Contacts permission লাগে"),
    Feature("Tasks, Notes, Memory", "Implemented", "ফোনেই সেভ থাকে"),
    Feature("Reminders", "Partially supported", "রিস্টার্টের পর মুছে যেতে পারে"),
    Feature("Camera + Vision", "Planned", "পরের ধাপ"),
    Feature("Wake word / Background service", "Planned", "পরের ধাপ"),
    Feature("Image-to-image editing", "Unsupported", "যাচাই করা API নেই, তাই দেওয়া হয়নি"),
    Feature("Live web search ভিতরে", "Partially supported", "এখন ব্রাউজারে সার্চ খোলে")
)

private fun colorFor(s: String) = when (s) {
    "Implemented", "Tested successfully" -> Color(0xFF66BB6A)
    "Requires API key", "Requires permission", "Requires model download" -> Color(0xFFFFC857)
    "Partially supported" -> Color(0xFFFFA726)
    "Planned" -> Color(0xFF4DD0E1)
    else -> Color(0xFFFF6B6B)
}

@Composable
fun StatusScreen() {
    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Text("Feature Status", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(
                "কোনো feature এখনো ফোনে \"Tested\" হিসেবে চিহ্নিত নয়। আপনি পরীক্ষা করে জানান।",
                fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp)
            )
        }
        items(features) { f ->
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(f.name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        Text(f.status, color = colorFor(f.status), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                    Text(f.note, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
