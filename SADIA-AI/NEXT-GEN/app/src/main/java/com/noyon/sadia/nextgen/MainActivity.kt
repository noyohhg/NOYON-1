package com.noyon.sadia.nextgen

import android.Manifest
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.util.Locale

private val Deep = Color(0xFF090817)
private val Panel = Color(0xFF1C1636)
private val Violet = Color(0xFFB79CFF)
private data class ChatLine(val text: String, val mine: Boolean)

class MainActivity : ComponentActivity() {
    private var tts: TextToSpeech? = null
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        tts = TextToSpeech(this) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale("bn", "BD")
                tts?.setSpeechRate(0.96f)
            }
        }
        setContent { SadiaApp { text ->
            tts?.speak(text, TextToSpeech.QUEUE_FLUSH, null, "sadia_reply")
        } }
    }
    override fun onDestroy() {
        tts?.stop()
        tts?.shutdown()
        super.onDestroy()
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SadiaApp(speak: (String) -> Unit) {
    val context = LocalContext.current
    val settings = remember { SecureSettings(context) }
    val ai = remember { AiCore(settings) }
    val scope = rememberCoroutineScope()
    var provider by remember { mutableStateOf(settings.provider()) }
    var personality by remember { mutableStateOf(settings.personality()) }
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var showSettings by remember { mutableStateOf(false) }
    var geminiKey by remember { mutableStateOf(settings.key(AiProvider.GEMINI)) }
    var chatKey by remember { mutableStateOf(settings.key(AiProvider.CHATGPT)) }
    var notice by remember { mutableStateOf("") }
    val history = remember { mutableStateListOf(ChatLine("হ্যালো! আমি SADIA AI। কীভাবে সাহায্য করতে পারি?", false)) }
    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        draft = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull() ?: draft
    }
    val micPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                .putExtra(RecognizerIntent.EXTRA_PROMPT, "SADIA AI-কে বলুন")
            runCatching { speechLauncher.launch(intent) }
                .onFailure { notice = "এই ডিভাইসে Speech Recognition পাওয়া যায়নি।" }
        } else notice = "Voice input-এর জন্য Microphone permission প্রয়োজন।"
    }

    MaterialTheme(colorScheme = darkColorScheme(
        primary = Violet, secondary = Color(0xFF70D9FF),
        background = Deep, surface = Panel
    )) {
        Scaffold(
            containerColor = Deep,
            topBar = {
                TopAppBar(
                    title = {
                        Column {
                            Text("SADIA AI", fontWeight = FontWeight.ExtraBold)
                            Text("Your Bengali-first companion", color = Violet,
                                style = MaterialTheme.typography.labelSmall)
                        }
                    },
                    actions = {
                        IconButton(onClick = { showSettings = true }) {
                            Icon(Icons.Default.Settings, "Settings", tint = Violet)
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Deep, titleContentColor = Color.White
                    )
                )
            }
        ) { padding ->
            Column(
                Modifier.fillMaxSize().padding(padding)
                    .background(Brush.verticalGradient(listOf(Deep, Color(0xFF21133F), Deep)))
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = Panel)
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SadiaOrb(Modifier.size(76.dp))
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text("SADIA is online", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("বাংলা • Voice • AI Chat", color = Violet,
                                style = MaterialTheme.typography.bodySmall)
                            Text(personality.title, color = Color.LightGray,
                                style = MaterialTheme.typography.labelSmall)
                        }
                        AssistChip(
                            onClick = {
                                provider = if (provider == AiProvider.GEMINI) AiProvider.CHATGPT else AiProvider.GEMINI
                                settings.saveProvider(provider)
                            },
                            label = { Text(if (provider == AiProvider.GEMINI) "Gemini" else "ChatGPT") }
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                LazyColumn(
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    items(history) { line ->
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = if (line.mine) Arrangement.End else Arrangement.Start
                        ) {
                            Surface(
                                color = if (line.mine) Color(0xFF6346A6) else Panel,
                                shape = RoundedCornerShape(18.dp),
                                modifier = Modifier.widthIn(max = 310.dp)
                            ) {
                                Text(line.text, Modifier.padding(13.dp), color = Color.White)
                            }
                        }
                    }
                    if (busy) item { Text("SADIA ভাবছে…", color = Violet) }
                }
                if (notice.isNotBlank()) {
                    Text(notice, color = Color(0xFFFFA5B5), style = MaterialTheme.typography.bodySmall)
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    OutlinedTextField(
                        value = draft,
                        onValueChange = { draft = it },
                        modifier = Modifier.weight(1f),
                        placeholder = { Text("মেসেজ লিখুন বা মাইকে বলুন…") },
                        maxLines = 4,
                        shape = RoundedCornerShape(22.dp)
                    )
                    IconButton(onClick = { micPermission.launch(Manifest.permission.RECORD_AUDIO) }) {
                        Icon(Icons.Default.Mic, "Speak", tint = Violet)
                    }
                    IconButton(
                        enabled = draft.isNotBlank() && !busy,
                        onClick = {
                            val prompt = draft.trim()
                            draft = ""
                            notice = ""
                            history.add(ChatLine(prompt, true))
                            busy = true
                            scope.launch {
                                try {
                                    val prior = history.dropLast(1).map { it.mine to it.text }
                                    val answer = ai.reply(prompt, prior)
                                    history.add(ChatLine(answer, false))
                                    speak(answer)
                                } catch (e: Exception) {
                                    notice = e.message ?: "AI connection failed"
                                    history.add(ChatLine("দুঃখিত, এখন উত্তর দিতে পারছি না। API key ও Internet পরীক্ষা করুন।", false))
                                } finally { busy = false }
                            }
                        }
                    ) { Icon(Icons.Default.Send, "Send", tint = Violet) }
                }
                Text(
                    "AI output ভুল হতে পারে। কল, মেসেজ বা অন্য সংবেদনশীল কাজের আগে যাচাই করুন।",
                    color = Color(0xFFAAA2BD),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(top = 7.dp)
                )
            }
        }
        if (showSettings) {
            AlertDialog(
                onDismissRequest = { showSettings = false },
                title = { Text("SADIA AI Settings") },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("AI Provider")
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = provider == AiProvider.GEMINI,
                                onClick = { provider = AiProvider.GEMINI },
                                label = { Text("Gemini") }
                            )
                            FilterChip(
                                selected = provider == AiProvider.CHATGPT,
                                onClick = { provider = AiProvider.CHATGPT },
                                label = { Text("ChatGPT") }
                            )
                        }
                        Text("Personality")
                        var expanded by remember { mutableStateOf(false) }
                        ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
                            OutlinedTextField(
                                value = personality.title, onValueChange = {},
                                readOnly = true, label = { Text("AI personality") },
                                modifier = Modifier.menuAnchor().fillMaxWidth()
                            )
                            ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                SadiaPersonality.entries.forEach { item ->
                                    DropdownMenuItem(
                                        text = { Text(item.title) },
                                        onClick = { personality = item; expanded = false }
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = geminiKey, onValueChange = { geminiKey = it },
                            label = { Text("Gemini API key") }, singleLine = true
                        )
                        OutlinedTextField(
                            value = chatKey, onValueChange = { chatKey = it },
                            label = { Text("OpenAI API key") }, singleLine = true
                        )
                        Text("Keys are encrypted on this device. For public releases, route requests through your own secure backend.",
                            style = MaterialTheme.typography.bodySmall)
                    }
                },
                confirmButton = {
                    TextButton(onClick = {
                        settings.saveKey(AiProvider.GEMINI, geminiKey)
                        settings.saveKey(AiProvider.CHATGPT, chatKey)
                        settings.saveProvider(provider)
                        settings.savePersonality(personality)
                        showSettings = false
                    }) { Text("Save") }
                },
                dismissButton = { TextButton(onClick = { showSettings = false }) { Text("Cancel") } },
                containerColor = Panel
            )
        }
    }
}

@Composable
private fun SadiaOrb(modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "orb")
    val pulse by transition.animateFloat(
        initialValue = 0.88f, targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ), label = "pulse"
    )
    Canvas(modifier) {
        val center = Offset(size.width / 2, size.height / 2)
        val radius = size.minDimension * 0.36f * pulse
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color(0xFFE5D9FF), Color(0xFF9A6BFF), Color(0xFF37206E), Color.Transparent),
                center, radius * 1.8f
            ),
            radius = radius * 1.8f,
            center = center
        )
        drawCircle(
            brush = Brush.linearGradient(
                listOf(Color(0xFFEEE7FF), Color(0xFF9D75FF), Color(0xFF31205E))
            ),
            radius = radius,
            center = center
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.55f),
            radius = radius * 0.42f,
            center = Offset(center.x - radius * 0.28f, center.y - radius * 0.32f)
        )
        drawCircle(
            color = Violet.copy(alpha = 0.55f),
            radius = radius * 1.35f,
            center = center,
            style = Stroke(width = 1.5.dp.toPx())
        )
    }
}
