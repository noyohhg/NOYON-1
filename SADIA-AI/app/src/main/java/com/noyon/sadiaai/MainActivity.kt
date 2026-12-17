package com.noyon.sadiaai

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.util.Locale

private val Night = Color(0xFF100B25)
private val CardPurple = Color(0xFF251943)
private val Accent = Color(0xFFA78BFA)
private data class Message(val text: String, val mine: Boolean)

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    override fun onCreate(savedInstanceState: Bundle?) { super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { if (it == TextToSpeech.SUCCESS) tts?.language = Locale("bn", "BD") }
        setContent { SadiaScreen { text -> tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sadia") } }
    }
    override fun onDestroy() { tts?.shutdown(); super.onDestroy() }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SadiaScreen(speak: (String) -> Unit) {
    val context = LocalContext.current
    val store = remember { KeyStore(context) }
    val engine = remember { ChatEngine(store) }
    val scope = rememberCoroutineScope()
    var provider by remember { mutableStateOf(store.selected()) }
    var prompt by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var openKey by remember { mutableStateOf(store.get(AiProvider.OPENAI)) }
    var gemKey by remember { mutableStateOf(store.get(AiProvider.GEMINI)) }
    var error by remember { mutableStateOf("") }
    val messages = remember { mutableStateListOf(Message("আসসালামু আলাইকুম! আমি SADIA AI। কীভাবে সাহায্য করতে পারি?", false)) }
    val speech = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        prompt = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull() ?: prompt
    }
    val mic = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) { val i = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM).putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD"); runCatching { speech.launch(i) }.onFailure { error = "Speech recognition পাওয়া যায়নি।" } }
        else error = "Microphone permission প্রয়োজন।"
    }
    MaterialTheme(colorScheme = darkColorScheme(primary = Accent, background = Night, surface = CardPurple)) {
        Scaffold(containerColor = Night, topBar = { TopAppBar(title = { Column {
            Text("SADIA AI", fontWeight = FontWeight.Bold)
            Text("Personal Assistant • বাংলা", color = Accent, style = MaterialTheme.typography.labelSmall)
        } }, actions = { IconButton(onClick = { settings = true }) { Icon(Icons.Default.Settings, "Settings") } }, colors = TopAppBarDefaults.topAppBarColors(containerColor = Night, titleContentColor = Color.White)) }) { padding ->
            Column(Modifier.fillMaxSize().padding(padding).background(Brush.verticalGradient(listOf(Night, Color(0xFF28164A), Night))).padding(16.dp)) {
                Card(colors = CardDefaults.cardColors(containerColor = CardPurple), shape = RoundedCornerShape(22.dp)) {
                    Row(Modifier.fillMaxWidth().padding(15.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.size(48.dp).background(Accent.copy(alpha = .2f), CircleShape), contentAlignment = Alignment.Center) { Text("S", color = Accent, fontWeight = FontWeight.Black) }
                        Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text("Sadia is ready", color = Color.White, fontWeight = FontWeight.SemiBold); Text("AI Chat • Voice Assistant", color = Color.LightGray, style = MaterialTheme.typography.bodySmall) }
                        AssistChip(onClick = { provider = if (provider == AiProvider.GEMINI) AiProvider.OPENAI else AiProvider.GEMINI; store.select(provider) }, label = { Text(provider.name) })
                    }
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(Modifier.weight(1f).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(messages) { m -> Row(Modifier.fillMaxWidth(), horizontalArrangement = if (m.mine) Arrangement.End else Arrangement.Start) {
                        Surface(color = if (m.mine) Color(0xFF6445A5) else CardPurple, shape = RoundedCornerShape(18.dp), modifier = Modifier.widthIn(max = 310.dp)) { Text(m.text, Modifier.padding(14.dp), color = Color.White) }
                    } }
                    if (busy) item { Text("SADIA লিখছে…", color = Accent) }
                }
                if (error.isNotBlank()) Text(error, color = Color(0xFFFF9C9C), style = MaterialTheme.typography.bodySmall)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(value = prompt, onValueChange = { prompt = it }, modifier = Modifier.weight(1f), placeholder = { Text("মেসেজ লিখুন…") }, shape = RoundedCornerShape(24.dp), maxLines = 4)
                    IconButton(onClick = { mic.launch(Manifest.permission.RECORD_AUDIO) }) { Icon(Icons.Default.Mic, "Voice", tint = Accent) }
                    IconButton(enabled = prompt.isNotBlank() && !busy, onClick = {
                        val q = prompt.trim(); prompt = ""; error = ""; messages.add(Message(q, true)); busy = true
                        scope.launch { try { val answer = engine.ask(provider, q); messages.add(Message(answer, false)); speak(answer) }
                            catch (e: Exception) { error = e.message ?: "AI request failed"; messages.add(Message("উত্তর পাওয়া যায়নি। API key ও internet connection পরীক্ষা করো।", false)) }
                            finally { busy = false } }
                    }) { Icon(Icons.Default.Send, "Send", tint = Accent) }
                }
            }
        }
        if (settings) AlertDialog(onDismissRequest = { settings = false }, title = { Text("SADIA AI Settings") },
            text = { Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("AI Provider"); Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(selected = provider == AiProvider.GEMINI, onClick = { provider = AiProvider.GEMINI; store.select(provider) }, label = { Text("Gemini") })
                    FilterChip(selected = provider == AiProvider.OPENAI, onClick = { provider = AiProvider.OPENAI; store.select(provider) }, label = { Text("OpenAI") })
                }
                OutlinedTextField(gemKey, { gemKey = it }, label = { Text("Gemini API Key") }, singleLine = true)
                OutlinedTextField(openKey, { openKey = it }, label = { Text("OpenAI API Key") }, singleLine = true)
                Text("API keys encrypted local storage-এ রাখা হয়।", style = MaterialTheme.typography.bodySmall)
            } }, confirmButton = { TextButton(onClick = { store.save(AiProvider.GEMINI, gemKey); store.save(AiProvider.OPENAI, openKey); settings = false }) { Text("Save") } },
            dismissButton = { TextButton(onClick = { settings = false }) { Text("Cancel") } }, containerColor = CardPurple)
    }
}
