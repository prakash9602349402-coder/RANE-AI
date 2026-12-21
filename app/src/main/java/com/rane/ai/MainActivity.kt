package com.rane.ai

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID
import kotlin.math.sin

private const val API_BASE =
    "https://rane-ai.prakash9602349402.workers.dev/api"

private const val PREFS = "rane_ai_settings"
private const val USER_KEY = "rane_user_id"
private const val CHAT_KEY = "rane_conversation_id"

private val RaneBackground = Color(0xFF10131C)
private val RaneCard = Color(0xFF1B2030)
private val RanePurple = Color(0xFF6745AC)
private val RaneCyan = Color(0xFF35D6E8)

data class ChatMessage(
    val id: Long = System.nanoTime(),
    val text: String,
    val isUser: Boolean,
    val timestamp: Long = System.currentTimeMillis()
)

data class ConversationItem(
    val conversationId: String,
    val title: String,
    val updatedAt: String = ""
)

data class AvatarProfile(
    val name: String = "PICASSU",
    val type: String = "Robot",
    val gender: String = "Male",
    val ageGroup: String = "Young Adult",
    val personality: String = "Serious",
    val language: String = "Hindi",
    val voicePitch: Float = 0.75f,
    val voiceSpeed: Float = 0.90f
)

data class WaveSettings(
    val color: Color = RaneCyan,
    val speed: Float = 1f,
    val height: Float = 60f,
    val count: Int = 5,
    val thickness: Float = 2.5f,
    val glow: Boolean = true,
    val automatic: Boolean = true
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor =
            android.graphics.Color.rgb(16, 19, 28)

        window.navigationBarColor =
            android.graphics.Color.rgb(16, 19, 28)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = RanePurple,
                    secondary = RaneCyan,
                    background = RaneBackground,
                    surface = RaneCard
                )
            ) {
                RaneAIApp()
            }
        }
    }
}
@Composable
private fun RaneAIApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val prefs = remember {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    }

    var screen by remember { mutableStateOf("main") }
    var avatar by remember { mutableStateOf(AvatarProfile()) }
    var waves by remember { mutableStateOf(WaveSettings()) }

    val messages = remember {
        mutableStateListOf<ChatMessage>()
    }

    val conversations = remember {
        mutableStateListOf<ConversationItem>()
    }

    var userId by remember { mutableStateOf("") }
    var conversationId by remember { mutableStateOf("") }
    var input by remember { mutableStateOf("") }
    var loading by remember { mutableStateOf(false) }
    var listening by remember { mutableStateOf(false) }
    var speaking by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("तैयार हूँ") }
    var attachmentStatus by remember { mutableStateOf("") }

    var recognizer by remember {
        mutableStateOf<SpeechRecognizer?>(null)
    }

    var tts by remember {
        mutableStateOf<TextToSpeech?>(null)
    }

    fun stopSpeaking() {
        tts?.stop()
        speaking = false
    }

    fun speakAnswer(raw: String) {
        val clean = raw
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("[*_`#>]"), "")
            .replace(Regex("[\\p{So}\\p{Cn}]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (clean.isNotBlank()) {
            tts?.setPitch(avatar.voicePitch)
            tts?.setSpeechRate(avatar.voiceSpeed)
            tts?.speak(
                clean,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "RANE_REPLY"
            )
        }
    }

    fun saveConversation(id: String) {
        conversationId = id
        prefs.edit().putString(CHAT_KEY, id).apply()
    }

    fun createNewChat() {
        messages.clear()
        conversationId = ""
        prefs.edit().remove(CHAT_KEY).apply()
        status = "नई बातचीत तैयार है"
    }

    fun sendMessage(raw: String) {
        val message = raw.trim()

        if (message.isBlank() || loading) return

        messages.add(
            ChatMessage(
                text = message,
                isUser = true
            )
        )

        input = ""
        loading = true
        stopSpeaking()
        status = "PICASSU सोच रहा है..."

        scope.launch {
            try {
                if (userId.isBlank()) {
                    throw Exception("यूज़र अभी तैयार नहीं है")
                }

                if (conversationId.isBlank()) {
                    val newId = createRaneConversation(
                        userId,
                        message.take(45)
                    )
                    saveConversation(newId)
                }

                val answer = sendRaneMessage(
                    userId,
                    conversationId,
                    message
                )

                messages.add(
                    ChatMessage(
                        text = answer,
                        isUser = false
                    )
                )

                status = "जवाब तैयार है"
                speakAnswer(answer)

            } catch (e: Exception) {
                messages.add(
                    ChatMessage(
                        text = "त्रुटि: ${e.message ?: "सर्वर से जवाब नहीं मिला"}",
                        isUser = false
                    )
                )

                status = "संदेश भेजने में समस्या हुई"

            } finally {
                loading = false
            }
        }
    }
    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                try {
                    val intent = Intent(
                        RecognizerIntent.ACTION_RECOGNIZE_SPEECH
                    ).apply {
                        putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                        )
                        putExtra(
                            RecognizerIntent.EXTRA_LANGUAGE,
                            "hi-IN"
                        )
                    }

                    recognizer?.startListening(intent)
                    listening = true
                    status = "सुन रहा हूँ..."

                } catch (_: Exception) {
                    status = "माइक शुरू नहीं हो पाया"
                }
            } else {
                status = "माइक की अनुमति नहीं मिली"
            }
        }

    val photoPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri ->
            attachmentStatus =
                if (uri != null) {
                    "फोटो चुनी गई है"
                } else {
                    ""
                }
        }

    val videoPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri ->
            attachmentStatus =
                if (uri != null) {
                    "वीडियो चुना गया है"
                } else {
                    ""
                }
        }

    val filePicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri ->
            attachmentStatus =
                if (uri != null) {
                    "फ़ाइल चुनी गई है"
                } else {
                    ""
                }
        }

    DisposableEffect(context) {
        val speech =
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                SpeechRecognizer.createSpeechRecognizer(context)
            } else {
                null
            }

        recognizer = speech

        speech?.setRecognitionListener(
            object : RecognitionListener {

                override fun onReadyForSpeech(params: Bundle?) {
                    listening = true
                }

                override fun onBeginningOfSpeech() {
                    status = "सुन रहा हूँ..."
                }

                override fun onRmsChanged(rmsdB: Float) {}

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    listening = false
                    status = "समझ रहा हूँ..."
                }

                override fun onError(error: Int) {
                    listening = false
                    status = "आवाज़ समझ नहीं आई"
                }

                override fun onResults(results: Bundle?) {
                    listening = false

                    val spoken = results
                        ?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )
                        ?.firstOrNull()

                    if (!spoken.isNullOrBlank()) {
                        sendMessage(spoken)
                    } else {
                        status = "कुछ सुनाई नहीं दिया"
                    }
                }

                override fun onPartialResults(
                    partialResults: Bundle?
                ) {}

                override fun onEvent(
                    eventType: Int,
                    params: Bundle?
                ) {}
            }
        )

        val engine = TextToSpeech(context) { result ->
            if (result == TextToSpeech.SUCCESS) {
                tts?.language = Locale("hi", "IN")
                tts?.setPitch(avatar.voicePitch)
                tts?.setSpeechRate(avatar.voiceSpeed)
            }
        }

        tts = engine

        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {

                override fun onStart(utteranceId: String?) {
                    speaking = true
                }

                override fun onDone(utteranceId: String?) {
                    speaking = false
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    speaking = false
                }
            }
        )

        onDispose {
            speech?.destroy()
            engine.stop()
            engine.shutdown()
            recognizer = null
            tts = null
        }
    }
    suspend fun openConversation(id: String) {
        conversationId = id
        messages = loadRaneMessages(userId, id)
        screen = "chat"
    }

    LaunchedEffect(Unit) {
        try {
            val savedUser = prefs.getString("user_id", "") ?: ""
            userId = initializeRaneUser(savedUser)
            prefs.edit().putString("user_id", userId).apply()

            conversations = loadRaneConversations(userId)

            val savedChat = prefs.getString("last_conversation_id", "") ?: ""
            if (savedChat.isNotBlank()) {
                conversationId = savedChat
                messages = loadRaneMessages(userId, savedChat)
            }

            status = "R@NE AI तैयार है"
        } catch (e: Exception) {
            status = "डेटाबेस से जुड़ने में समस्या"
        }
    }

    when (screen) {
        "avatar" -> {
            AvatarStudio(
                profile = avatar,
                onBack = { screen = "chat" },
                onSave = { updated ->
                    avatar = updated
                    prefs.edit()
                        .putString("avatar_name", updated.name)
                        .putFloat("voice_pitch", updated.pitch)
                        .putFloat("voice_speed", updated.speed)
                        .apply()

                    tts?.setPitch(updated.pitch)
                    tts?.setSpeechRate(updated.speed)
                    screen = "chat"
                }
            )
        }

        "waves" -> {
            WaveStudio(
                settings = waveSettings,
                onBack = { screen = "chat" },
                onSave = { updated ->
                    waveSettings = updated
                    screen = "chat"
                }
            )
        }

        "history" -> {
            HistoryStudio(
                conversations = conversations,
                messages = messages,
                currentConversationId = conversationId,
                onBack = { screen = "chat" },
                onNewChat = {
                    createNewChat()
                    screen = "chat"
                },
                onOpenConversation = { id ->
                    scope.launch {
                        openConversation(id)
                    }
                }
            )
        }

        else -> {
            MainScreen(
                messages = messages,
                input = input,
                onInputChange = { input = it },
                onSend = {
                    sendMessage(input)
                },
                onMic = {
                    if (listening) {
                        speech?.stopListening()
                        listening = false
                    } else {
                        val permission = ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        )

                        if (permission == PackageManager.PERMISSION_GRANTED) {
                            val intent = Intent(
                                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
                            ).apply {
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                                )
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE,
                                    "hi-IN"
                                )
                                putExtra(
                                    RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                                    "hi-IN"
                                )
                            }
                            stopSpeaking()
                            speech?.startListening(intent)
                        } else {
                            permissionLauncher.launch(
                                Manifest.permission.RECORD_AUDIO
                            )
                        }
                    }
                },
                onStopSpeaking = { stopSpeaking() },
                onNewChat = { createNewChat() },
                onHistory = { screen = "history" },
                onAvatar = { screen = "avatar" },
                onWaves = { screen = "waves" },
                onPhoto = { photoPicker.launch("image/*") },
                onVideo = { videoPicker.launch("video/*") },
                onFile = { filePicker.launch("*/*") },
                avatar = avatar,
                waveSettings = waveSettings,
                loading = loading,
                listening = listening,
                speaking = speaking,
                status = status,
                attachmentStatus = attachmentStatus
            )
        }
    }
}
@Composable
private fun MainScreen(
    messages: List<ChatMessage>,
    input: String,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
    onMic: () -> Unit,
    onStopSpeaking: () -> Unit,
    onNewChat: () -> Unit,
    onHistory: () -> Unit,
    onAvatar: () -> Unit,
    onWaves: () -> Unit,
    onPhoto: () -> Unit,
    onVideo: () -> Unit,
    onFile: () -> Unit,
    avatar: AvatarProfile,
    waveSettings: WaveSettings,
    loading: Boolean,
    listening: Boolean,
    speaking: Boolean,
    status: String,
    attachmentStatus: String
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "R@NE AI",
                    color = RaneCyan,
                    style = MaterialTheme.typography.headlineSmall
                )
                Text(
                    text = avatar.name,
                    color = Color.White,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Row {
                TextButton(onClick = onHistory) {
                    Text("इतिहास")
                }
                TextButton(onClick = onNewChat) {
                    Text("नई चैट")
                }
            }
        }

        Divider(color = RanePurple)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            TextButton(onClick = onAvatar) {
                Text("अवतार")
            }
            TextButton(onClick = onWaves) {
                Text("वेव")
            }
            TextButton(onClick = onStopSpeaking) {
                Text("आवाज़ रोकें")
            }
        }

        Text(
            text = status,
            color = RaneCyan,
            style = MaterialTheme.typography.bodySmall
        )

        if (attachmentStatus.isNotBlank()) {
            Text(
                text = attachmentStatus,
                color = Color.LightGray,
                style = MaterialTheme.typography.bodySmall
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            reverseLayout = false
        ) {
            items(messages) { message ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp),
                    horizontalArrangement = if (message.isUser) {
                        Arrangement.End
                    } else {
                        Arrangement.Start
                    }
                ) {
                    Surface(
                        color = if (message.isUser) {
                            RanePurple
                        } else {
                            RaneCard
                        },
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = message.text,
                            color = Color.White,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        if (loading) {
            Text(
                text = "PICASSU सोच रहा है...",
                color = RaneCyan,
                modifier = Modifier.padding(6.dp)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = onInputChange,
                modifier = Modifier.weight(1f),
                placeholder = { Text("अपना संदेश लिखें") },
                maxLines = 4
            )

            Spacer(modifier = Modifier.width(6.dp))

            Button(
                onClick = onSend,
                enabled = input.isNotBlank() && !loading
            ) {
                Text("भेजें")
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            TextButton(onClick = onMic) {
                Text(if (listening) "सुनना बंद" else "माइक")
            }
            TextButton(onClick = onPhoto) {
                Text("फोटो")
            }
            TextButton(onClick = onVideo) {
                Text("वीडियो")
            }
            TextButton(onClick = onFile) {
                Text("फाइल")
            }
        }
    }
}
@Composable
private fun AvatarStudio(
    profile: AvatarProfile,
    onBack: () -> Unit,
    onSave: (AvatarProfile) -> Unit
) {
    var name by remember { mutableStateOf(profile.name) }
    var type by remember { mutableStateOf(profile.type) }
    var gender by remember { mutableStateOf(profile.gender) }
    var age by remember { mutableStateOf(profile.age) }
    var personality by remember {
        mutableStateOf(profile.personality)
    }
    var language by remember {
        mutableStateOf(profile.language)
    }
    var pitch by remember { mutableFloatStateOf(profile.pitch) }
    var speed by remember { mutableFloatStateOf(profile.speed) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(16.dp)
    ) {
        Text(
            text = "Avatar Studio",
            color = RaneCyan,
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("अवतार का नाम") },
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text("अवतार का प्रकार", color = Color.White)
        StudioOptions(
            options = listOf("Robot", "Human", "Hybrid", "Cartoon"),
            selected = type,
            onSelect = { type = it }
        )

        Text("लिंग", color = Color.White)
        StudioOptions(
            options = listOf("Male", "Female"),
            selected = gender,
            onSelect = { gender = it }
        )

        Text("आयु वर्ग", color = Color.White)
        StudioOptions(
            options = listOf("Child", "Young Adult", "Elderly"),
            selected = age,
            onSelect = { age = it }
        )

        Text("व्यक्तित्व", color = Color.White)
        StudioOptions(
            options = listOf(
                "Serious",
                "Friendly",
                "Calm",
                "Professional"
            ),
            selected = personality,
            onSelect = { personality = it }
        )

        Text("भाषा", color = Color.White)
        StudioOptions(
            options = listOf(
                "Hindi",
                "English",
                "Marwari",
                "Rajasthani"
            ),
            selected = language,
            onSelect = { language = it }
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "आवाज़ की पिच: ${"%.2f".format(pitch)}",
            color = Color.White
        )
        Slider(
            value = pitch,
            onValueChange = { pitch = it },
            valueRange = 0.5f..1.5f
        )

        Text(
            text = "बोलने की गति: ${"%.2f".format(speed)}",
            color = Color.White
        )
        Slider(
            value = speed,
            onValueChange = { speed = it },
            valueRange = 0.5f..1.5f
        )

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(onClick = onBack) {
                Text("वापस")
            }

            Button(
                onClick = {
                    onSave(
                        profile.copy(
                            name = name,
                            type = type,
                            gender = gender,
                            age = age,
                            personality = personality,
                            language = language,
                            pitch = pitch,
                            speed = speed
                        )
                    )
                }
            ) {
                Text("सेव करें")
            }
        }
    }
}
@Composable
private fun StudioOptions(
    options: List<String>,
    selected: String,
    onSelect: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
    ) {
        options.chunked(2).forEach { rowOptions ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                rowOptions.forEach { option ->
                    val active = option == selected

                    OutlinedButton(
                        onClick = { onSelect(option) },
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = if (active) {
                                RanePurple
                            } else {
                                Color.Transparent
                            },
                            contentColor = Color.White
                        )
                    ) {
                        Text(option)
                    }
                }

                if (rowOptions.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun WaveStudio(
    settings: WaveSettings,
    onBack: () -> Unit,
    onSave: (WaveSettings) -> Unit
) {
    var color by remember {
        mutableStateOf(settings.color)
    }
    var style by remember {
        mutableStateOf(settings.style)
    }
    var speed by remember {
        mutableFloatStateOf(settings.speed)
    }
    var height by remember {
        mutableFloatStateOf(settings.height)
    }
    var enabled by remember {
        mutableStateOf(settings.enabled)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(16.dp)
    ) {
        Text(
            text = "Wave Studio",
            color = RaneCyan,
            style = MaterialTheme.typography.headlineSmall
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text("वेव का रंग", color = Color.White)
        StudioOptions(
            options = listOf("Cyan", "Purple", "White", "Green"),
            selected = color,
            onSelect = { color = it }
        )

        Text("वेव की शैली", color = Color.White)
        StudioOptions(
            options = listOf("Smooth", "Bars", "Pulse", "Circle"),
            selected = style,
            onSelect = { style = it }
        )

        Text(
            text = "गति: ${"%.1f".format(speed)}",
            color = Color.White
        )
        Slider(
            value = speed,
            onValueChange = { speed = it },
            valueRange = 0.2f..3f
        )

        Text(
            text = "ऊँचाई: ${"%.0f".format(height)}",
            color = Color.White
        )
        Slider(
            value = height,
            onValueChange = { height = it },
            valueRange = 60f..240f
        )

        Row(
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = enabled,
                onCheckedChange = { enabled = it }
            )
            Text("वेव चालू रखें", color = Color.White)
        }

        Spacer(modifier = Modifier.weight(1f))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(onClick = onBack) {
                Text("वापस")
            }

            Button(
                onClick = {
                    onSave(
                        settings.copy(
                            color = color,
                            style = style,
                            speed = speed,
                            height = height,
                            enabled = enabled
                        )
                    )
                }
            ) {
                Text("सेव करें")
            }
        }
    }
}
@Composable
private fun HorizontalSoundWaves(
    settings: WaveSettings,
    active: Boolean,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(
        label = "RaneWaveAnimation"
    )

    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (1800 / settings.speed)
                    .toInt()
                    .coerceAtLeast(300),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "RaneWavePhase"
    )

    val waveColor = when (settings.color) {
        "Purple" -> RanePurple
        "White" -> Color.White
        "Green" -> Color.Green
        else -> RaneCyan
    }

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(settings.height.dp)
    ) {
        if (!settings.enabled) return@Canvas

        val centerY = size.height / 2f
        val count = 48
        val gap = size.width / count
        val maxHeight = size.height * 0.42f

        if (settings.style == "Circle") {
            val radius = 18.dp.toPx() +
                if (active) {
                    abs(sin(phase)) * maxHeight * 0.35f
                } else {
                    0f
                }

            drawCircle(
                color = waveColor,
                radius = radius,
                center = Offset(size.width / 2f, centerY)
            )
        } else {
            for (i in 0 until count) {
                val progress = i.toFloat() / count
                val wave = abs(
                    sin(phase + progress * 12f)
                )

                val barHeight = if (active) {
                    maxHeight * (0.15f + wave * 0.85f)
                } else {
                    maxHeight * 0.08f
                }

                val x = gap * i + gap / 2f

                if (settings.style == "Smooth") {
                    drawLine(
                        color = waveColor,
                        start = Offset(x, centerY - barHeight),
                        end = Offset(x, centerY + barHeight),
                        strokeWidth = 2.dp.toPx()
                    )
                } else if (settings.style == "Pulse") {
                    drawCircle(
                        color = waveColor,
                        radius = (2f + wave * 4f).dp.toPx(),
                        center = Offset(x, centerY)
                    )
                } else {
                    drawLine(
                        color = waveColor,
                        start = Offset(x, centerY - barHeight),
                        end = Offset(x, centerY + barHeight),
                        strokeWidth = 4.dp.toPx()
                    )
                }
            }
        }
    }
}
@Composable
private fun HistoryStudio(
    conversations: List<ConversationItem>,
    messages: List<ChatMessage>,
    currentConversationId: String,
    onBack: () -> Unit,
    onNewChat: () -> Unit,
    onOpenConversation: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "History Studio",
                color = RaneCyan,
                style = MaterialTheme.typography.headlineSmall
            )

            TextButton(onClick = onBack) {
                Text("वापस")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Button(
            onClick = onNewChat,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("नई बातचीत शुरू करें")
        }

        Text(
            text = "सभी बातचीत",
            color = Color.White,
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.padding(vertical = 12.dp)
        )

        if (conversations.isEmpty()) {
            Text(
                text = "अभी कोई पुरानी बातचीत उपलब्ध नहीं है।",
                color = Color.LightGray
            )
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f)
            ) {
                items(
                    items = conversations,
                    key = { it.conversationId }
                ) { item ->
                    val selected =
                        item.conversationId == currentConversationId

                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 5.dp)
                            .clickable {
                                onOpenConversation(item.conversationId)
                            },
                        color = if (selected) {
                            RanePurple
                        } else {
                            RaneCard
                        },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Text(
                                text = item.title,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium
                            )

                            Text(
                                text = item.updatedAt,
                                color = Color.LightGray,
                                style = MaterialTheme.typography.bodySmall
                            )

                            if (selected) {
                                Text(
                                    text = "वर्तमान बातचीत",
                                    color = RaneCyan,
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "वर्तमान चैट के संदेश: ${messages.size}",
            color = RaneCyan,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
private suspend fun raneApiRequest(
    path: String,
    method: String = "GET",
    body: JSONObject? = null
): JSONObject = withContext(Dispatchers.IO) {

    val connection = URL("$API_BASE$path")
        .openConnection() as java.net.HttpURLConnection

    try {
        connection.requestMethod = method
        connection.connectTimeout = 20000
        connection.readTimeout = 30000
        connection.setRequestProperty(
            "Content-Type",
            "application/json"
        )
        connection.setRequestProperty(
            "Accept",
            "application/json"
        )

        if (body != null) {
            connection.doOutput = true
            connection.outputStream.use { output ->
                output.write(body.toString().toByteArray())
            }
        }

        val responseCode = connection.responseCode
        val stream = if (responseCode in 200..299) {
            connection.inputStream
        } else {
            connection.errorStream
        }

        val responseText = stream?.bufferedReader()?.use {
            it.readText()
        } ?: "{}"

        val result = JSONObject(responseText)

        if (responseCode !in 200..299) {
            throw Exception(
                result.optString(
                    "error",
                    "सर्वर त्रुटि: $responseCode"
                )
            )
        }

        result
    } finally {
        connection.disconnect()
    }
}

private suspend fun initializeRaneUser(
    savedUser: String
): String {
    val userId = if (savedUser.isNotBlank()) {
        savedUser
    } else {
        UUID.randomUUID().toString()
    }

    val body = JSONObject().apply {
        put("userId", userId)
    }

    raneApiRequest(
        path = "/users",
        method = "POST",
        body = body
    )

    return userId
}

private suspend fun createRaneConversation(
    userId: String
): String {
    val body = JSONObject().apply {
        put("userId", userId)
        put("title", "नई बातचीत")
    }

    val result = raneApiRequest(
        path = "/conversations",
        method = "POST",
        body = body
    )

    return result.optString(
        "conversationId",
        result.optString("id")
    ).ifBlank {
        throw Exception("बातचीत ID नहीं मिली")
    }
}
private suspend fun loadRaneConversations(
    userId: String
): List<ConversationItem> {
    val result = raneApiRequest(
        path = "/conversations?userId=$userId"
    )

    val array = result.optJSONArray("conversations")
        ?: result.optJSONArray("data")
        ?: JSONArray()

    return buildList {
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index)
                ?: continue

            add(
                ConversationItem(
                    conversationId = item.optString(
                        "conversationId",
                        item.optString("id")
                    ),
                    title = item.optString(
                        "title",
                        "नई बातचीत"
                    ),
                    updatedAt = item.optString(
                        "updatedAt",
                        ""
                    )
                )
            )
        }
    }
}

private suspend fun loadRaneMessages(
    userId: String,
    conversationId: String
): List<ChatMessage> {
    if (conversationId.isBlank()) return emptyList()

    val result = raneApiRequest(
        path = "/messages?userId=$userId&conversationId=$conversationId"
    )

    val array = result.optJSONArray("messages")
        ?: result.optJSONArray("data")
        ?: JSONArray()

    return buildList {
        for (index in 0 until array.length()) {
            val item = array.optJSONObject(index)
                ?: continue

            val role = item.optString(
                "role",
                item.optString("sender", "assistant")
            )

            val content = item.optString(
                "content",
                item.optString("text", "")
            )

            if (content.isNotBlank()) {
                add(
                    ChatMessage(
                        text = content,
                        isUser = role == "user"
                    )
                )
            }
        }
    }
}

private suspend fun sendRaneMessage(
    userId: String,
    conversationId: String,
    message: String
): String {
    val body = JSONObject().apply {
        put("userId", userId)
        put("conversationId", conversationId)
        put("message", message)
    }

    val result = raneApiRequest(
        path = "/chat",
        method = "POST",
        body = body
    )

    return result.optString(
        "reply",
        result.optString(
            "response",
            result.optString("message", "")
        )
    ).ifBlank {
        throw Exception("AI से खाली जवाब मिला")
    }
}
@Composable
private fun RaneAvatar(
    profile: AvatarProfile,
    speaking: Boolean,
    listening: Boolean,
    modifier: Modifier = Modifier
) {
    val glow = when {
        speaking -> RaneCyan
        listening -> RanePurple
        else -> Color.Gray
    }

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .size(150.dp)
                .background(
                    color = RaneCard,
                    shape = CircleShape
                )
                .border(
                    width = 3.dp,
                    color = glow,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Canvas(
                modifier = Modifier.size(112.dp)
            ) {
                val centerX = size.width / 2f
                val centerY = size.height / 2f

                drawCircle(
                    color = Color(0xFF26344B),
                    radius = size.minDimension * 0.46f
                )

                drawRoundRect(
                    color = RaneCyan,
                    topLeft = Offset(
                        centerX - 34.dp.toPx(),
                        centerY - 29.dp.toPx()
                    ),
                    size = Size(
                        68.dp.toPx(),
                        56.dp.toPx()
                    ),
                    cornerRadius = CornerRadius(16.dp.toPx())
                )

                val eyeY = centerY - 3.dp.toPx()
                val eyeOffset = 17.dp.toPx()

                drawCircle(
                    color = Color.White,
                    radius = 5.dp.toPx(),
                    center = Offset(
                        centerX - eyeOffset,
                        eyeY
                    )
                )

                drawCircle(
                    color = Color.White,
                    radius = 5.dp.toPx(),
                    center = Offset(
                        centerX + eyeOffset,
                        eyeY
                    )
                )

                drawLine(
                    color = Color.White,
                    start = Offset(
                        centerX - 12.dp.toPx(),
                        centerY + 13.dp.toPx()
                    ),
                    end = Offset(
                        centerX + 12.dp.toPx(),
                        centerY + 13.dp.toPx()
                    ),
                    strokeWidth = 2.dp.toPx()
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = profile.name,
            color = RaneCyan,
            style = MaterialTheme.typography.titleMedium
        )

        Text(
            text = when {
                speaking -> "बोल रहा हूँ..."
                listening -> "सुन रहा हूँ..."
                else -> "तैयार हूँ"
            },
            color = Color.White,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
@Composable
private fun RaneAvatarWavePanel(
    profile: AvatarProfile,
    waveSettings: WaveSettings,
    speaking: Boolean,
    listening: Boolean,
    loading: Boolean
) {
    val active = speaking || listening || loading

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                RaneCard,
                RoundedCornerShape(18.dp)
            )
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        RaneAvatar(
            profile = profile,
            speaking = speaking,
            listening = listening,
            modifier = Modifier.padding(8.dp)
        )

        HorizontalSoundWaves(
            settings = waveSettings,
            active = active,
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            text = when {
                speaking -> "PICASSU बोल रहा है"
                listening -> "PICASSU आपकी बात सुन रहा है"
                loading -> "PICASSU जवाब तैयार कर रहा है"
                else -> "PICASSU तैयार है"
            },
            color = RaneCyan,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}
private fun cleanTextForSpeech(text: String): String {
    return text
        .replace(Regex("https?://\\S+"), "")
        .replace(Regex("```[\\s\\S]*?```"), " ")
        .replace(Regex("`([^`]*)`"), "$1")
        .replace(Regex("\\*\\*(.*?)\\*\\*"), "$1")
        .replace(Regex("[*_#~]"), "")
        .replace(
            Regex("[\\uD800-\\uDBFF][\\uDC00-\\uDFFF]"),
            ""
        )
        .replace(Regex("\\s+"), " ")
        .trim()
}
@Composable
private fun RaneStatusPanel(
    status: String,
    listening: Boolean,
    speaking: Boolean,
    loading: Boolean
) {
    val indicatorColor = when {
        speaking -> RaneCyan
        listening -> RanePurple
        loading -> Color.Yellow
        else -> Color.Gray
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                RaneCard,
                RoundedCornerShape(12.dp)
            )
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(
                    indicatorColor,
                    CircleShape
                )
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column {
            Text(
                text = when {
                    speaking -> "PICASSU बोल रहा है"
                    listening -> "PICASSU सुन रहा है"
                    loading -> "जवाब तैयार हो रहा है"
                    else -> "PICASSU तैयार है"
                },
                color = Color.White,
                style = MaterialTheme.typography.titleSmall
            )

            Text(
                text = status,
                color = Color.LightGray,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}
private suspend fun checkRaneServer(): String {
    return try {
        val result = raneApiRequest(
            path = "/status"
        )

        val success = result.optBoolean(
            "success",
            false
        )

        val database = result.optString(
            "database",
            "unknown"
        )

        if (success && database == "connected") {
            "R@NE AI सर्वर और डेटाबेस जुड़े हुए हैं।"
        } else {
            "सर्वर मिला, लेकिन डेटाबेस की स्थिति जाँचें।"
        }
    } catch (e: Exception) {
        "सर्वर कनेक्शन असफल: ${
            e.message ?: "अज्ञात त्रुटि"
        }"
    }
}

private fun validateRaneMessage(
    message: String
): String? {
    val cleaned = message.trim()

    return when {
        cleaned.isEmpty() ->
            "कृपया पहले संदेश लिखें।"

        cleaned.length > 12000 ->
            "संदेश बहुत लंबा है।"

        else -> null
    }
}
