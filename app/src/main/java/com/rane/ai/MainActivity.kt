package com.rane.ai

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener

import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

import androidx.core.content.ContextCompat

import org.json.JSONArray
import org.json.JSONObject

import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

import kotlin.concurrent.thread
import kotlin.math.sin

private const val RANE_API_URL =
    "https://rane-ai.prakash9602349402.workers.dev/api/chat"

private val RanePurple = Color(0xFF6745AC)
private val RaneBackground = Color(0xFF10131C)
private val RaneCard = Color(0xFF1C2130)

data class ChatMessage(
    val text: String,
    val isUser: Boolean
)

data class WaveSettings(
    val color: Color = Color(0xFF8B6CFF),
    val speed: Float = 1f,
    val height: Float = 24f,
    val count: Int = 5,
    val thickness: Float = 2.5f,
    val glow: Float = 0.7f,
    val automatic: Boolean = true
)

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = RanePurple,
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

    var screen by remember {
        mutableStateOf("welcome")
    }

    var avatarName by remember {
        mutableStateOf("PICASSU")
    }

    var avatarType by remember {
        mutableStateOf("Robot")
    }

    var avatarColor by remember {
        mutableStateOf(Color(0xFF8B6CFF))
    }

    var waveSettings by remember {
        mutableStateOf(WaveSettings())
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = RaneBackground
    ) {
        when (screen) {

            "welcome" -> WelcomeScreen {
                screen = "main"
            }

            "main" -> MainScreen(
                avatarName = avatarName,
                avatarType = avatarType,
                avatarColor = avatarColor,
                waveSettings = waveSettings,
                onAvatarStudio = {
                    screen = "avatar"
                },
                onWaveStudio = {
                    screen = "wave"
                }
            )

            "avatar" -> AvatarStudio(
                name = avatarName,
                type = avatarType,
                color = avatarColor,
                onNameChange = {
                    avatarName = it
                },
                onTypeChange = {
                    avatarType = it
                },
                onColorChange = {
                    avatarColor = it
                },
                onBack = {
                    screen = "main"
                }
            )

            "wave" -> WaveStudio(
                settings = waveSettings,
                onSettingsChange = {
                    waveSettings = it
                },
                onBack = {
                    screen = "main"
                }
            )
        }
    }
}

private fun requestRaneAI(
    conversation: List<ChatMessage>,
    onResult: (String) -> Unit
) {
    thread {

        var answer = ""
        var connection: HttpURLConnection? = null

        try {
            val messages = JSONArray()

            conversation.takeLast(18).forEach { message ->

                messages.put(
                    JSONObject()
                        .put(
                            "role",
                            if (message.isUser) "user" else "assistant"
                        )
                        .put("content", message.text)
                )
            }

            val body = JSONObject()
                .put("messages", messages)

            connection = URL(RANE_API_URL)
                .openConnection() as HttpURLConnection

            connection.requestMethod = "POST"
            connection.connectTimeout = 20000
            connection.readTimeout = 60000
            connection.doOutput = true

            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=utf-8"
            )

            connection.outputStream.use { output ->
                output.write(
                    body.toString().toByteArray(Charsets.UTF_8)
                )
            }

            val status = connection.responseCode

            val stream = if (status in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }

            val responseText = stream?.bufferedReader()?.use {
                it.readText()
            }.orEmpty()

            if (responseText.isBlank()) {
                answer = "सर्वर से खाली जवाब मिला। HTTP $status"
            } else {
                val response = JSONObject(responseText)

                answer = response.optString("reply").trim()

                if (answer.isBlank()) {
                    answer = response.optString(
                        "error",
                        "AI से खाली जवाब मिला।"
                    )
                }

                if (status !in 200..299) {
                    answer = "सर्वर त्रुटि (HTTP $status): $answer"
                }
            }

        } catch (exception: Exception) {

            answer = "कनेक्शन में समस्या है: ${
                exception.localizedMessage ?: "इंटरनेट जाँचें"
            }"

        } finally {
            connection?.disconnect()
        }

        Handler(Looper.getMainLooper()).post {
            onResult(answer)
        }
    }
}
