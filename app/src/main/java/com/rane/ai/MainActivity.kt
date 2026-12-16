package com.rane.ai

import android.Manifest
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
import org.json.JSONObject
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

        window.statusBarColor = android.graphics.Color.rgb(16, 19, 28)
        window.navigationBarColor = android.graphics.Color.rgb(16, 19, 28)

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

    val ttsEngine = remember {
        mutableStateOf<TextToSpeech?>(null)
    }

    val speechRecognizer = remember {
        mutableStateOf<SpeechRecognizer?>(null)
    }

    val latestAnswer = remember {
        mutableStateOf("")
    }

    val requestPermission =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                isListening = true
                voiceStatus = "सुन रहा हूँ..."
            } else {
                voiceStatus = "माइक्रोफोन अनुमति आवश्यक है"
            }
        }

    DisposableEffect(context) {
        val engine = TextToSpeech(context) { result ->
            if (result == TextToSpeech.SUCCESS) {
                ttsEngine.value?.language = Locale("hi", "IN")
            }
        }

        ttsEngine.value = engine

        onDispose {
            speechRecognizer.value?.destroy()
            speechRecognizer.value = null

            engine.stop()
            engine.shutdown()
            ttsEngine.value = null
        }
    }

    fun stopSpeaking() {
        ttsEngine.value?.stop()
        isSpeaking = false
    }

    fun speakAnswer(text: String) {
        val engine = ttsEngine.value ?: return
        stopSpeaking()

        val cleanText = text
            .replace(Regex("```[\\s\\S]*?```"), " ")
            .replace(Regex("[#*_`>]"), "")
            .replace(Regex("\\s+"), " ")
            .trim()

        if (cleanText.isNotBlank()) {
            val result = engine.speak(
                cleanText,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "RANE_AI_REPLY"
            )

            isSpeaking = result == TextToSpeech.SUCCESS
        }
    }

    fun startListening() {
        if (isSpeaking) stopSpeaking()

        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            voiceStatus = "इस डिवाइस पर Voice Recognition उपलब्ध नहीं है"
            return
        }

        if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermission.launch(Manifest.permission.RECORD_AUDIO)
            return
        }

        isListening = true
        voiceStatus = "सुन रहा हूँ..."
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
                val text = messageInput.trim()
                if (text.isNotEmpty() && !isLoading) {
                    messages.add(ChatMessage(text = text, isUser = true))
                    messageInput = ""
                    isLoading = true

                    scope.launch {
                        val answer = sendRaneMessage(text)
                        messages.add(
                            ChatMessage(text = answer, isUser = false)
                        )
                        latestAnswer.value = answer
                        isLoading = false
                        speakAnswer(answer)
                    }
                }
            },
            onVoice = {
                if (isListening) {
                    speechRecognizer.value?.stopListening()
                    isListening = false
                    voiceStatus = "तैयार हूँ"
                } else {
                    startListening()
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

private suspend fun sendRaneMessage(
    userMessage: String
): String = withContext(Dispatchers.IO) {

    var connection: HttpURLConnection? = null

    try {
        connection = (URL(RANE_API_URL).openConnection()
                as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 20000
            readTimeout = 60000
            doOutput = true
            setRequestProperty(
                "Content-Type",
                "application/json; charset=utf-8"
            )
            setRequestProperty("Accept", "application/json")
        }

        val requestBody = JSONObject().apply {
            put(
                "messages",
                org.json.JSONArray().put(
                    JSONObject().apply {
                        put("role", "user")
                        put("content", userMessage)
                    }
                )
            )
        }

        connection.outputStream.use { output ->
            output.write(
                requestBody.toString().toByteArray(Charsets.UTF_8)
            )
            output.flush()
        }

        val responseCode = connection.responseCode

        val responseStream = if (responseCode in 200..299) {
            connection.inputStream
        } else {
            connection.errorStream
        }

        val responseText = responseStream?.bufferedReader()?.use {
            it.readText()
        }.orEmpty()

        if (responseCode !in 200..299) {
            return@withContext when (responseCode) {
                401, 403 -> "AI सेवा की अनुमति में समस्या है।"
                429 -> "अभी सर्वर पर अधिक अनुरोध हैं। थोड़ी देर बाद प्रयास करें।"
                in 500..599 -> "AI सर्वर में अस्थायी समस्या है।"
                else -> "सर्वर से जवाब नहीं मिला। कृपया फिर प्रयास करें।"
            }
        }

        if (responseText.isBlank()) {
            return@withContext "AI सर्वर से खाली जवाब मिला।"
        }

        val json = JSONObject(responseText)

        val reply = json.optString("reply", "").trim()

        if (reply.isNotBlank()) {
            reply
        } else {
            "AI से उपयोगी जवाब नहीं मिला। कृपया फिर प्रयास करें।"
        }

    } catch (e: java.net.SocketTimeoutException) {
        "सर्वर से जवाब आने में अधिक समय लग रहा है।"
    } catch (e: java.net.UnknownHostException) {
        "इंटरनेट कनेक्शन उपलब्ध नहीं है।"
    } catch (e: Exception) {
        "AI से संपर्क करने में समस्या हुई: ${e.localizedMessage ?: "अज्ञात त्रुटि"}"
    } finally {
        connection?.disconnect()
    }
}

