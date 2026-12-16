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
