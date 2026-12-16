package com.rane.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

private const val RANE_API_URL =
    "https://rane-ai.prakash9602349402.workers.dev/api/chat"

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
fun RaneAIApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentScreen by remember { mutableStateOf("main") }
    var avatar by remember { mutableStateOf(AvatarProfile()) }
    var waveSettings by remember { mutableStateOf(WaveSettings()) }

    val messages = remember {
        mutableStateListOf<ChatMessage>()
    }

    var messageInput by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var voiceStatus by remember { mutableStateOf("तैयार हूँ") }

    var speechRecognizer by remember {
        mutableStateOf<SpeechRecognizer?>(null)
    }

    var ttsEngine by remember {
        mutableStateOf<TextToSpeech?>(null)
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                startVoiceRecognition(
                    speechRecognizer,
                    context
                )
            } else {
                voiceStatus = "माइक्रोफोन अनुमति आवश्यक है"
            }
        }

    fun stopSpeaking() {
        ttsEngine?.stop()
        isSpeaking = false
    }

    fun speakAnswer(text: String) {
        val engine = ttsEngine ?: return

        val cleanText = text
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("```|[#*_`>]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (cleanText.isNotBlank()) {
            stopSpeaking()
            val result = engine.speak(
                cleanText,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "RANE_AI_REPLY"
            )
            isSpeaking = result == TextToSpeech.SUCCESS
        }
    }

    fun sendMessage(text: String) {
        val cleanMessage = text.trim()
        if (cleanMessage.isEmpty() || isLoading) return

        messages.add(
            ChatMessage(text = cleanMessage, isUser = true)
        )
        messageInput = ""
        isLoading = true

        scope.launch {
            val answer = sendRaneMessage(cleanMessage)
            messages.add(
                ChatMessage(text = answer, isUser = false)
            )
            isLoading = false
            speakAnswer(answer)
        }
    }

    DisposableEffect(context) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engineLanguageSetup(ttsEngine)
            }
        }

        ttsEngine = engine

        val recognizer = if (
            SpeechRecognizer.isRecognitionAvailable(context)
        ) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }

        speechRecognizer = recognizer

        recognizer?.setRecognitionListener(
            object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    voiceStatus = "सुन रहा हूँ..."
                }

                override fun onBeginningOfSpeech() {}
                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    isListening = false
                    voiceStatus = "जवाब तैयार हो रहा है..."
                }

                override fun onError(error: Int) {
                    isListening = false
                    voiceStatus = "आवाज़ पहचानने में समस्या हुई"
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    val spokenText = results
                        ?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )
                        ?.firstOrNull()

                    if (!spokenText.isNullOrBlank()) {
                        sendMessage(spokenText)
                    } else {
                        voiceStatus = "आवाज़ समझ नहीं आई"
                    }
                }

                override fun onPartialResults(results: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            }
        )

        onDispose {
            recognizer?.destroy()
            engine.stop()
            engine.shutdown()
            speechRecognizer = null
            ttsEngine = null
        }
    }
    when (currentScreen) {
        "main" -> MainScreen(
            messages = messages,
            messageInput = messageInput,
            onMessageChange = { messageInput = it },
            isListening = isListening,
            isSpeaking = isSpeaking,
            isLoading = isLoading,
            voiceStatus = voiceStatus,
            avatar = avatar,
            waveSettings = waveSettings,
            onSend = {
                sendMessage(messageInput)
            },
            onVoice = {
                if (isListening) {
                    speechRecognizer?.stopListening()
                    isListening = false
                    voiceStatus = "तैयार हूँ"
                } else {
                    if (isSpeaking) stopSpeaking()

                    if (
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                    ) {
                        startVoiceRecognition(
                            speechRecognizer,
                            context
                        )
                    } else {
                        permissionLauncher.launch(
                            Manifest.permission.RECORD_AUDIO
                        )
                    }
                }
            },
            onAvatar = { currentScreen = "avatar" },
            onWaves = { currentScreen = "waves" },
            onStopSpeaking = { stopSpeaking() }
        )

        "avatar" -> AvatarStudio(
            avatar = avatar,
            onAvatarChange = { avatar = it },
            onBack = { currentScreen = "main" }
        )

        "waves" -> WaveStudio(
            settings = waveSettings,
            onSettingsChange = { waveSettings = it },
            onBack = { currentScreen = "main" }
        )
    }
}

private fun engineLanguageSetup(
    engine: TextToSpeech?
) {
    engine ?: return

    val result = engine.setLanguage(
        Locale("hi", "IN")
    )

    if (
        result == TextToSpeech.LANG_MISSING_DATA ||
        result == TextToSpeech.LANG_NOT_SUPPORTED
    ) {
        engine.language = Locale.getDefault()
    }

    engine.setSpeechRate(0.90f)
    engine.setPitch(0.75f)
}

private fun startVoiceRecognition(
    recognizer: SpeechRecognizer?,
    context: android.content.Context
) {
    recognizer ?: return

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
        putExtra(
            RecognizerIntent.EXTRA_MAX_RESULTS,
            3
        )
        putExtra(
            RecognizerIntent.EXTRA_PARTIAL_RESULTS,
            true
        )
    }

    try {
        recognizer.startListening(intent)
    } catch (e: Exception) {
        android.util.Log.e(
            "RANE_AI",
            "Voice recognition start failed",
            e
        )
    }
}
@Composable
fun MainScreen(
    messages: SnapshotStateList<ChatMessage>,
    messageInput: String,
    onMessageChange: (String) -> Unit,
    isListening: Boolean,
    isSpeaking: Boolean,
    isLoading: Boolean,
    voiceStatus: String,
    avatar: AvatarProfile,
    waveSettings: WaveSettings,
    onSend: () -> Unit,
    onVoice: () -> Unit,
    onAvatar: () -> Unit,
    onWaves: () -> Unit,
    onStopSpeaking: () -> Unit
) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    "R@NE AI",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    voiceStatus,
                    color = RaneCyan,
                    fontSize = 12.sp
                )
            }

            IconButton(onClick = onAvatar) {
                Icon(
                    Icons.Default.MoreVert,
                    contentDescription = "Avatar Studio",
                    tint = Color.White
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
            contentAlignment = Alignment.Center
        ) {
            HorizontalSoundWaves(
                settings = waveSettings,
                active = isListening || isSpeaking || isLoading
            )

            AvatarFigure(
                name = avatar.name,
                type = avatar.type
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(
                items = messages,
                key = { it.id }
            ) { message ->
                ChatBubble(message = message)
            }

            if (isLoading) {
                item {
                    Text(
                        "PICASSU जवाब तैयार कर रहा है...",
                        color = RaneCyan,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(RaneCard)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    // Attachment picker का कनेक्शन आगे आएगा।
                }
            ) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Attachment",
                    tint = RaneCyan
                )
            }

            BasicTextField(
                value = messageInput,
                onValueChange = onMessageChange,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                textStyle = TextStyle(
                    color = Color.White,
                    fontSize = 15.sp
                ),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(
                    RaneCyan
                ),
                decorationBox = { innerTextField ->
                    Box {
                        if (messageInput.isEmpty()) {
                            Text(
                                "अपना संदेश लिखें...",
                                color = Color.Gray,
                                fontSize = 14.sp
                            )
                        }
                        innerTextField()
                    }
                }
            )

            IconButton(onClick = onVoice) {
                Icon(
                    Icons.Default.Mic,
                    contentDescription = "Voice Assistant",
                    tint = if (isListening || isSpeaking) {
                        RaneCyan
                    } else {
                        Color.White
                    }
                )
            }

            IconButton(
                onClick = onSend,
                enabled = messageInput.isNotBlank() && !isLoading
            ) {
                Icon(
                    Icons.Default.Send,
                    contentDescription = "Send",
                    tint = RaneCyan
                )
            }
        }
    }
}
@Composable
fun ChatBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) {
            Arrangement.End
        } else {
            Arrangement.Start
        }
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(
                    if (message.isUser) RanePurple else RaneCard
                )
                .padding(13.dp)
        ) {
            Text(
                text = message.text,
                color = Color.White,
                fontSize = 15.sp,
                lineHeight = 22.sp
            )
        }
    }
}

@Composable
fun AvatarFigure(
    name: String,
    type: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier.size(
                width = 150.dp,
                height = 175.dp
            )
        ) {
            val centerX = size.width / 2f
            val headWidth = size.width * 0.62f
            val headHeight = size.height * 0.43f
            val headTop = size.height * 0.06f

            drawRoundRect(
                color = Color(0xFF424C60),
                topLeft = Offset(
                    centerX - headWidth / 2,
                    headTop
                ),
                size = Size(headWidth, headHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    24.dp.toPx()
                )
            )

            drawRoundRect(
                color = Color(0xFF182435),
                topLeft = Offset(
                    centerX - headWidth * 0.40f,
                    headTop + headHeight * 0.18f
                ),
                size = Size(
                    headWidth * 0.80f,
                    headHeight * 0.56f
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    12.dp.toPx()
                )
            )

            val eyeY = headTop + headHeight * 0.43f
            val eyeOffset = headWidth * 0.20f

            drawCircle(
                color = RaneCyan,
                radius = 5.dp.toPx(),
                center = Offset(centerX - eyeOffset, eyeY)
            )

            drawCircle(
                color = RaneCyan,
                radius = 5.dp.toPx(),
                center = Offset(centerX + eyeOffset, eyeY)
            )

            drawLine(
                color = RaneCyan,
                start = Offset(
                    centerX - 12.dp.toPx(),
                    headTop + headHeight * 0.65f
                ),
                end = Offset(
                    centerX + 12.dp.toPx(),
                    headTop + headHeight * 0.65f
                ),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )

            drawRoundRect(
                color = Color(0xFF59677D),
                topLeft = Offset(
                    centerX - size.width * 0.39f,
                    size.height * 0.55f
                ),
                size = Size(
                    size.width * 0.78f,
                    size.height * 0.39f
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    25.dp.toPx()
                )
            )

            drawCircle(
                color = RanePurple,
                radius = 9.dp.toPx(),
                center = Offset(centerX, size.height * 0.68f)
            )
        }

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = name,
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = type,
            color = RaneCyan,
            fontSize = 12.sp
        )
    }
}
