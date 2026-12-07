package com.akhil.sarah

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.CalendarContract
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.akhil.sarah.automation.SarahAccessibilityService
import com.akhil.sarah.data.GeminiClient
import com.akhil.sarah.data.SecretStore
import com.akhil.sarah.voice.VoiceController
import kotlinx.coroutines.launch
import java.util.Locale

private val Ink = Color(0xFF090D16)
private val Panel = Color(0xFF121A28)
private val Line = Color(0xFF263348)
private val Accent = Color(0xFF8AA7FF)
private val Muted = Color(0xFF9BAAC0)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = android.graphics.Color.rgb(9, 13, 22)
        window.navigationBarColor = android.graphics.Color.rgb(9, 13, 22)
        setContent { SarahApp() }
    }
}

@Composable
private fun SarahApp() {
    val context = LocalContext.current
    val activity = context as Activity
    val store = remember { SecretStore(context) }
    val client = remember { GeminiClient() }
    val scope = rememberCoroutineScope()
    var apiKey by remember { mutableStateOf(store.getGeminiKey()) }
    var page by remember { mutableStateOf("home") }
    var draft by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("Ready when you are.") }
    var voiceName by remember { mutableStateOf(store.getVoiceName()) }
    var voices by remember { mutableStateOf<List<android.speech.tts.Voice>>(emptyList()) }
    val messages = remember { mutableStateListOf<Pair<String, String>>() }
    val voiceController = remember { VoiceController(context) { voices = it } }
    DisposableEffect(Unit) { onDispose { voiceController.shutdown() } }

    val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull().orEmpty()
            if (spoken.isNotBlank()) draft = spoken
        }
    }
    val speechPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) launchSpeech(activity, speechLauncher) else status = "Microphone permission is needed for voice input."
    }

    MaterialTheme(colorScheme = darkColorScheme(background = Ink, surface = Panel, primary = Accent, onBackground = Color.White, onSurface = Color.White)) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF101A2A), Ink, Color(0xFF090D16))))) {
            Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp)) {
                Row(Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(40.dp).background(Brush.linearGradient(listOf(Accent, Color(0xFF586CBA))), CircleShape), Alignment.Center) {
                        Icon(Icons.Default.AutoAwesome, null, tint = Ink, modifier = Modifier.size(22.dp))
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("SARAH", fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp)
                        Text("PERSONAL ASSISTANT", fontSize = 9.sp, color = Muted, letterSpacing = 1.8.sp)
                    }
                    IconButton(onClick = { page = if (page == "settings") "home" else "settings" }) {
                        Icon(if (page == "settings") Icons.Default.Close else Icons.Default.Tune, "Settings", tint = Muted)
                    }
                }
                if (page == "settings") {
                    SettingsPage(apiKey, { apiKey = it; store.setGeminiKey(it) }, voices, voiceName, {
                        voiceName = it; store.setVoiceName(it)
                    }, status, {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
                    })
                } else {
                    HomePage(messages, draft, { draft = it }, busy, status,
                        onSend = {
                            val prompt = draft.trim()
                            if (prompt.isNotEmpty() && !busy) {
                                messages.add("You" to prompt); draft = ""
                                val localAction = handleLocalCommand(context, prompt)
                                if (localAction != null) {
                                    messages.add("Sarah" to localAction)
                                    status = "Phone action handled"
                                } else {
                                busy = true; status = "Sarah is thinking…"
                                scope.launch {
                                    try {
                                        val answer = client.reply(apiKey, prompt, messages.dropLast(1).toList())
                                        messages.add("Sarah" to answer); status = "Response ready"
                                        voiceController.speak(answer, voiceName)
                                    } catch (e: Exception) { status = e.message ?: "Something went wrong."; messages.add("Sarah" to status) }
                                    finally { busy = false }
                                }
                                }
                            }
                        },
                        onMic = { if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == android.content.pm.PackageManager.PERMISSION_GRANTED) launchSpeech(activity, speechLauncher) else speechPermission.launch(Manifest.permission.RECORD_AUDIO) },
                        onVoice = { if (voices.isNotEmpty()) voiceController.speak("Hello. I'm Sarah. How can I help?", voiceName) else status = "Your Android text-to-speech engine is still loading." },
                        onAccessibility = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) },
                        onGmail = { context.startActivity(Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:"))) },
                        onCalendar = { context.startActivity(Intent(Intent.ACTION_INSERT).setData(CalendarContract.Events.CONTENT_URI)) },
                        onApps = { }
                    )
                }
            }
        }
    }
}

private fun handleLocalCommand(context: android.content.Context, raw: String): String? {
    val command = raw.trim()
    val lower = command.lowercase(Locale.ROOT)
    if (lower in listOf("go home", "press home", "home screen")) {
        val ok = SarahAccessibilityService.instance?.goHome() == true
        return if (ok) "Taking you to the home screen." else "Enable Sarah Phone Control in Android Accessibility settings first."
    }
    if (lower in listOf("go back", "press back", "back")) {
        val ok = SarahAccessibilityService.instance?.goBack() == true
        return if (ok) "Going back." else "Enable Sarah Phone Control in Android Accessibility settings first."
    }
    val match = Regex("^(?:open|launch|start)\\s+(.+)$", RegexOption.IGNORE_CASE).find(command) ?: return null
    val requested = match.groupValues[1].trim().lowercase(Locale.ROOT)
    val pm = context.packageManager
    val apps = pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
    val app = apps.firstOrNull { it.loadLabel(pm).toString().equals(requested, true) }
        ?: apps.firstOrNull { it.loadLabel(pm).toString().lowercase(Locale.ROOT).contains(requested) }
    if (app != null) {
        val launch = pm.getLaunchIntentForPackage(app.activityInfo.packageName)
        if (launch != null) { context.startActivity(launch); return "Opening ${app.loadLabel(pm)}." }
    }
    return "I couldn't find an installed app named $requested."
}

private fun launchSpeech(activity: Activity, launcher: androidx.activity.result.ActivityResultLauncher<Intent>? = null) {
    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
        putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
        putExtra(RecognizerIntent.EXTRA_PROMPT, "Talk to Sarah")
    }
    try {
        if (launcher != null) launcher.launch(intent) else activity.startActivityForResult(intent, 700)
    } catch (_: Exception) { }
}

@Composable
private fun HomePage(
    messages: List<Pair<String, String>>, draft: String, onDraft: (String) -> Unit, busy: Boolean, status: String,
    onSend: () -> Unit, onMic: () -> Unit, onVoice: () -> Unit, onAccessibility: () -> Unit,
    onGmail: () -> Unit, onCalendar: () -> Unit, onApps: () -> Unit
) {
    var showApps by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val pm = context.packageManager
    val installedApps = remember { pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0).sortedBy { it.loadLabel(pm).toString().lowercase() } }
    if (showApps) {
        AlertDialog(onDismissRequest = { showApps = false }, containerColor = Panel, title = { Text("Open an app") },
            text = { LazyColumn(Modifier.heightIn(max = 420.dp)) { items(installedApps) { app ->
                Row(Modifier.fillMaxWidth().clickable {
                    pm.getLaunchIntentForPackage(app.activityInfo.packageName)?.let { context.startActivity(it) }
                    showApps = false
                }.padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(app.loadLabel(pm).toString(), modifier = Modifier.weight(1f), color = Color.White, fontSize = 14.sp)
                    Icon(Icons.Default.OpenInNew, null, tint = Accent, modifier = Modifier.size(18.dp))
                }
            } } }, confirmButton = { TextButton(onClick = { showApps = false }) { Text("Close") } })
    }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 18.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Box(Modifier.size(116.dp).background(Brush.radialGradient(listOf(Color(0xFF334B7B), Color(0x223C5A9A), Color.Transparent)), CircleShape), Alignment.Center) {
                    Box(Modifier.size(72.dp).background(Brush.linearGradient(listOf(Color(0xFF9CB8FF), Color(0xFF4C659C))), CircleShape), Alignment.Center) {
                        Icon(Icons.Default.GraphicEq, null, tint = Color(0xFF0B1322), modifier = Modifier.size(34.dp))
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Good to have you here.", fontSize = 21.sp, fontWeight = FontWeight.SemiBold)
                Text(status, color = Muted, fontSize = 12.sp)
            }
        }
        Text("QUICK ACTIONS", color = Muted, fontSize = 10.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.SemiBold)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            QuickAction("Apps", Icons.Default.Apps, { showApps = true }, Modifier.weight(1f))
            QuickAction("Calendar", Icons.Default.CalendarMonth, onCalendar, Modifier.weight(1f))
            QuickAction("Gmail", Icons.Default.MailOutline, onGmail, Modifier.weight(1f))
            QuickAction("Control", Icons.Default.AccessibilityNew, onAccessibility, Modifier.weight(1f))
        }
        Text("CONVERSATION", color = Muted, fontSize = 10.sp, letterSpacing = 1.8.sp, fontWeight = FontWeight.SemiBold)
        LazyColumn(Modifier.weight(1f).fillMaxWidth().padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (messages.isEmpty()) item {
                Surface(color = Color(0x66131D2D), shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(16.dp)) {
                        Text("I'm Sarah.", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                        Spacer(Modifier.height(4.dp))
                        Text("Ask me a question, speak naturally, or use a quick action above. Add your Gemini API key in Settings to begin.", color = Muted, fontSize = 13.sp, lineHeight = 19.sp)
                    }
                }
            }
            items(messages) { (who, text) ->
                val isSarah = who == "Sarah"
                Surface(color = if (isSarah) Color(0xCC172337) else Color(0xCC202D43), shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line), modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(13.dp)) {
                        Text(who.uppercase(), color = Accent, fontSize = 9.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(5.dp)); Text(text, fontSize = 14.sp, lineHeight = 20.sp)
                    }
                }
            }
            if (busy) item { LinearProgressIndicator(Modifier.fillMaxWidth(), color = Accent, trackColor = Panel) }
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onMic, modifier = Modifier.size(48.dp).background(Panel, CircleShape)) { Icon(Icons.Default.Mic, "Speak", tint = Accent) }
            Spacer(Modifier.width(8.dp))
            OutlinedTextField(value = draft, onValueChange = onDraft, modifier = Modifier.weight(1f), placeholder = { Text("Message Sarah…", color = Muted) }, shape = RoundedCornerShape(18.dp), singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Accent, unfocusedBorderColor = Line, focusedTextColor = Color.White, unfocusedTextColor = Color.White))
            Spacer(Modifier.width(8.dp))
            IconButton(onClick = onSend, enabled = !busy, modifier = Modifier.size(48.dp).background(Accent, CircleShape)) { Icon(Icons.Default.ArrowUpward, "Send", tint = Ink) }
        }
        TextButton(onClick = onVoice, modifier = Modifier.align(Alignment.CenterHorizontally)) { Icon(Icons.Default.VolumeUp, null, tint = Muted); Spacer(Modifier.width(6.dp)); Text("Test Sarah's voice", color = Muted, fontSize = 12.sp) }
    }
}

@Composable
private fun QuickAction(label: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, modifier: Modifier) {
    Surface(onClick = onClick, modifier = modifier.height(76.dp), color = Color(0xAA172337), shape = RoundedCornerShape(16.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
            Icon(icon, null, tint = Accent, modifier = Modifier.size(22.dp)); Spacer(Modifier.height(6.dp)); Text(label, fontSize = 10.sp, color = Color.White)
        }
    }
}

@Composable
private fun SettingsPage(apiKey: String, onKey: (String) -> Unit, voices: List<android.speech.tts.Voice>, voiceName: String, onVoice: (String) -> Unit, status: String, onAccessibility: () -> Unit) {
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Settings", fontSize = 25.sp, fontWeight = FontWeight.SemiBold)
        Text("Connect Sarah to an AI model and personalize her voice.", color = Muted, fontSize = 13.sp)
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            Column(Modifier.padding(16.dp)) {
                Text("GEMINI API KEY", color = Accent, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(10.dp))
                var reveal by remember { mutableStateOf(false) }
                OutlinedTextField(value = apiKey, onValueChange = onKey, modifier = Modifier.fillMaxWidth(), placeholder = { Text("Paste your API key") }, singleLine = true, visualTransformation = if (reveal) androidx.compose.ui.text.input.VisualTransformation.None else PasswordVisualTransformation(), trailingIcon = { IconButton(onClick = { reveal = !reveal }) { Icon(if (reveal) Icons.Default.VisibilityOff else Icons.Default.Visibility, "Show or hide key") } }, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Accent, unfocusedBorderColor = Line, focusedTextColor = Color.White, unfocusedTextColor = Color.White))
                Text("Saved encrypted on this phone. It is not included in your GitHub code or APK build. Gemini API usage may incur charges.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
                Spacer(Modifier.height(8.dp)); Text("Get a key: aistudio.google.com/app/apikey", color = Accent, fontSize = 12.sp)
            }
        }
        Surface(color = Panel, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            Column(Modifier.padding(16.dp)) {
                Text("SARAH'S VOICE", color = Accent, fontSize = 10.sp, letterSpacing = 1.5.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(8.dp))
                if (voices.isEmpty()) Text("Loading voices from your Android speech engine…", color = Muted, fontSize = 12.sp)
                else voices.forEachIndexed { index, voice ->
                    Row(Modifier.fillMaxWidth().clickable { onVoice(voice.name) }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = voiceName == voice.name || (voiceName.isBlank() && index == 0), onClick = { onVoice(voice.name) })
                        Column(Modifier.weight(1f)) { Text("Voice ${index + 1}", fontWeight = FontWeight.Medium); Text("${voice.locale.displayName} · ${voice.name}", color = Muted, fontSize = 10.sp) }
                    }
                }
                Text("Available voices depend on the speech engine installed on your phone. Male/female labels cannot be reliably detected from Android voice metadata.", color = Muted, fontSize = 11.sp, lineHeight = 16.sp)
            }
        }
        Surface(onClick = onAccessibility, color = Panel, shape = RoundedCornerShape(18.dp), border = androidx.compose.foundation.BorderStroke(1.dp, Line)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AccessibilityNew, null, tint = Accent); Spacer(Modifier.width(12.dp)); Column(Modifier.weight(1f)) { Text("Phone control permission", fontWeight = FontWeight.SemiBold); Text("Review and enable Sarah in Android Accessibility settings.", color = Muted, fontSize = 11.sp) }; Icon(Icons.Default.ChevronRight, null, tint = Muted)
            }
        }
        Text(status, color = Muted, fontSize = 11.sp)
    }
}

