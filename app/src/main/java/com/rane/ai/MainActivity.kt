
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
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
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

private const val RANE_API_URL =
    "https://rane-ai.prakash9602349402.workers.dev/api/chat"

private val RanePurple = Color(0xFF6745AC)
private val RaneBackground = Color(0xFF10131C)
private val RaneCard = Color(0xFF1C2130)

data class ChatMessage(
    val text: String,
    val isUser: Boolean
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
    var screen by remember { mutableStateOf("welcome") }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = RaneBackground
    ) {
        when (screen) {
            "welcome" -> WelcomeScreen {
                screen = "home"
            }

            "home" -> HomeScreen(
                onChat = { screen = "chat" },
                onVoice = { screen = "chat" },
                onSettings = { screen = "settings" }
            )

            "chat" -> ChatScreen(
                onBack = { screen = "home" }
            )

            "settings" -> SettingsScreen(
                onBack = { screen = "home" }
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

            val body = JSONObject().put("messages", messages)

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
                        "AI से खाली जवाब मिला। कृपया दोबारा प्रयास करें।"
                    )
                }

                if (status !in 200..299) {
                    answer = "सर्वर त्रुटि (HTTP $status): $answer"
                }
            }
        } catch (exception: Exception) {
            answer = "कनेक्शन में समस्या है: ${
                exception.localizedMessage ?: "कृपया इंटरनेट जाँचें"
            }"
        } finally {
            connection?.disconnect()
        }

        Handler(Looper.getMainLooper()).post {
            onResult(answer)
        }
    }
}

