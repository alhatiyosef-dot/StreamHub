package com.example.streamhub

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import android.widget.Toast
import java.net.URL

private const val ALL = "الكل"
private val lockedRe = Regex("adult|xxx|18\\+|للكبار", RegexOption.IGNORE_CASE)
private fun isLocked(group: String) = lockedRe.containsMatchIn(group)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme()) { Home() } }
    }
}

@Composable
fun Home() {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("hub", Context.MODE_PRIVATE) }
    var sourceUrl by remember { mutableStateOf(prefs.getString("m3u", "") ?: "") }
    var channels by remember { mutableStateOf(M3uParser.parse(M3uParser.sample)) }
    var status by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf(ALL) }
    var unlocked by remember { mutableStateOf(false) }
    var showSource by remember { mutableStateOf(false) }
    var pinFor by remember { mutableStateOf<String?>(null) }
    var archive by remember { mutableStateOf<List<Channel>>(emptyList()) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(selected) {
        val subject = ArchiveSource.genres[selected] ?: return@LaunchedEffect
        archive = emptyList()
        status = "جاري التحميل..."
        status = try {
            archive = withContext(Dispatchers.IO) { ArchiveSource.search(subject, selected) }
            "تم تحميل ${archive.size} فيلم"
        } catch (e: Exception) { "فشل التحميل: ${e.message}" }
    }

    LaunchedEffect(sourceUrl) {
        if (sourceUrl.isBlank()) return@LaunchedEffect
        status = "جاري التحميل..."
        status = try {
            val text = withContext(Dispatchers.IO) { URL(sourceUrl).readText() }
            channels = M3uParser.parse(text)
            "تم تحميل ${channels.size} عنصر"
        } catch (e: Exception) { "فشل التحميل: ${e.message}" }
    }

    val groups = remember(channels) { listOf(ALL) + channels.map { it.group }.distinct().sorted() + ArchiveSource.genres.keys }
    val visible = if (selected in ArchiveSource.genres) archive else channels.filter {
        (selected == ALL || it.group == selected) && (!isLocked(it.group) || unlocked)
    }

    Column(Modifier.fillMaxSize().padding(24.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("StreamHub", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            Text(status, modifier = Modifier.padding(end = 16.dp))
            FocusButton("المصدر") { showSource = true }
        }
        Spacer(Modifier.height(12.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(groups) { g ->
                val label = if (isLocked(g) && !unlocked) "🔒 $g" else g
                FocusButton(label, highlighted = g == selected) {
                    if (isLocked(g) && !unlocked) pinFor = g else selected = g
                }
            }
        }
        Spacer(Modifier.height(16.dp))
        LazyVerticalGrid(
            columns = GridCells.Adaptive(220.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(visible) { ch ->
                FocusCard(ch) {
                    if (ch.url.startsWith("archive:")) {
                        scope.launch {
                            val u = try {
                                withContext(Dispatchers.IO) { ArchiveSource.resolve(ch.url.removePrefix("archive:")) }
                            } catch (e: Exception) { null }
                            if (u == null) Toast.makeText(ctx, "تعذر تشغيل الفيلم", Toast.LENGTH_SHORT).show()
                            else ctx.startActivity(Intent(ctx, PlayerActivity::class.java).putExtra("url", u))
                        }
                    } else {
                        ctx.startActivity(Intent(ctx, PlayerActivity::class.java).putExtra("url", ch.url))
                    }
                }
            }
        }
    }

    if (showSource) {
        var text by remember { mutableStateOf(sourceUrl) }
        AlertDialog(
            onDismissRequest = { showSource = false },
            title = { Text("رابط قائمة M3U (من مصدر مرخّص)") },
            text = { OutlinedTextField(text, { text = it }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    sourceUrl = text.trim()
                    prefs.edit().putString("m3u", sourceUrl).apply()
                    showSource = false
                }) { Text("حفظ") }
            },
            dismissButton = { TextButton(onClick = { showSource = false }) { Text("إلغاء") } }
        )
    }

    pinFor?.let { g ->
        var pin by remember { mutableStateOf("") }
        var wrong by remember { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { pinFor = null },
            title = { Text("أدخل الرمز (الافتراضي 1234)") },
            text = {
                Column {
                    OutlinedTextField(pin, { pin = it; wrong = false }, singleLine = true)
                    if (wrong) Text("رمز خاطئ", color = Color.Red)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val saved = prefs.getString("pin", "1234")
                    if (pin == saved) { unlocked = true; selected = g; pinFor = null } else wrong = true
                }) { Text("فتح") }
            },
            dismissButton = { TextButton(onClick = { pinFor = null }) { Text("إلغاء") } }
        )
    }
}

@Composable
fun FocusButton(label: String, highlighted: Boolean = false, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Button(
        onClick = onClick,
        modifier = Modifier.onFocusChanged { focused = it.isFocused },
        border = if (focused) BorderStroke(3.dp, Color.White) else null,
        colors = if (highlighted) ButtonDefaults.buttonColors()
        else ButtonDefaults.filledTonalButtonColors()
    ) { Text(label) }
}

@Composable
fun FocusCard(ch: Channel, onClick: () -> Unit) {
    var focused by remember { mutableStateOf(false) }
    Card(
        onClick = onClick,
        modifier = Modifier.height(110.dp).fillMaxWidth().onFocusChanged { focused = it.isFocused },
        border = if (focused) BorderStroke(4.dp, Color.White) else null
    ) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.Center) {
            Text(ch.name, style = MaterialTheme.typography.titleMedium, maxLines = 2)
            Text(ch.group, style = MaterialTheme.typography.bodySmall)
        }
    }
}
