package com.oro.ai

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File

private val ratios = listOf("1:1" to (1024 to 1024), "16:9" to (1280 to 720), "9:16" to (720 to 1280), "4:3" to (1024 to 768))

@Composable
fun ImageScreen(vm: OroViewModel) {
    val imgs by vm.images.collectAsState()
    val busy by vm.imgBusy.collectAsState()
    val err by vm.imgError.collectAsState()
    val prog by vm.imgProgress.collectAsState()
    var prompt by rememberSaveable { mutableStateOf("") }
    var ratio by rememberSaveable { mutableStateOf(0) }
    var count by rememberSaveable { mutableStateOf(1) }
    var enhance by rememberSaveable { mutableStateOf(vm.prefs.enhance) }

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("ছবি তৈরি", color = Gold, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = prompt, onValueChange = { prompt = it },
                    modifier = Modifier.fillMaxWidth(), minLines = 3,
                    label = { Text("কী ছবি চান? (বাংলা/Banglish/English)") }
                )
                Text("Aspect ratio", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ratios.forEachIndexed { i, r -> FilterChip(selected = ratio == i, onClick = { ratio = i }, label = { Text(r.first) }) }
                }
                Text("ছবির সংখ্যা", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    (1..4).forEach { n -> FilterChip(selected = count == n, onClick = { count = n }, label = { Text("$n") }) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Switch(checked = enhance, onCheckedChange = { enhance = it })
                    Text("  AI দিয়ে prompt উন্নত করো (OpenRouter)", fontSize = 13.sp)
                }
                Button(
                    onClick = {
                        val (w, h) = ratios[ratio].second
                        vm.generateImages(prompt, w, h, count, enhance)
                    },
                    enabled = !busy && prompt.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Generate") }
                if (busy) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.padding(end = 12.dp), strokeWidth = 2.dp)
                        Text(prog)
                    }
                }
                err?.let {
                    Text("⚠️ $it", color = MaterialTheme.colorScheme.error)
                    OutlinedButton(onClick = { vm.retryImage() }, enabled = !busy) { Text("আবার চেষ্টা করুন") }
                }
            }
        }
        items(imgs, key = { it.id }) { g -> ImageCard(g, vm) }
    }
}

@Composable
private fun ImageCard(g: GenImage, vm: OroViewModel) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    val file = File(ctx.filesDir, "images/${g.file}")
    val bmp = remember(g.file) {
        try {
            BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = 2 })?.asImageBitmap()
        } catch (e: Exception) {
            null
        }
    }
    Card {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (bmp != null) {
                Image(
                    bitmap = bmp, contentDescription = g.prompt,
                    modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.FillWidth
                )
            } else {
                Text("ছবি লোড করা যায়নি", color = MaterialTheme.colorScheme.error)
            }
            Text(g.prompt, maxLines = 3, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row {
                IconButton(onClick = {
                    vm.notice.value = if (try { saveToGallery(ctx, file) } catch (e: Exception) { false }) "Pictures/ORO-তে সেভ হয়েছে" else "সেভ করা যায়নি"
                }) { Icon(Icons.Filled.Download, contentDescription = "Save") }
                IconButton(onClick = {
                    try { shareImage(ctx, file) } catch (e: Exception) { vm.notice.value = "Share করা যায়নি" }
                }) { Icon(Icons.Filled.Share, contentDescription = "Share") }
                IconButton(onClick = {
                    clip.setText(AnnotatedString(g.prompt)); vm.notice.value = "Prompt কপি হয়েছে"
                }) { Icon(Icons.Filled.ContentCopy, contentDescription = "Copy prompt") }
                IconButton(onClick = { vm.deleteImage(g) }) { Icon(Icons.Filled.Delete, contentDescription = "Delete") }
            }
        }
    }
}
