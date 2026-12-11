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
import androidx.core.content.ContextCompat
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            RaneAIApp()
        }
    }
}

private enum class RaneScreen {
    WELCOME, HOME, CHAT, VOICE, SETTINGS
}

private data class ChatMessage(
    val text: String,
    val isUser: Boolean
)

private val purple = Color(0xFF6745AC)

@Composable
private fun RaneAIApp() {
    var screen by remember {
        mutableStateOf(RaneScreen.WELCOME)
    }

    MaterialTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFFFFF8FE)
        ) {
            when (screen) {
                RaneScreen.WELCOME -> WelcomeScreen {
                    screen = RaneScreen.HOME
                }

                RaneScreen.HOME -> DashboardScreen(
                    onChat = { screen = RaneScreen.CHAT },
                    onVoice = { screen = RaneScreen.VOICE },
                    onSettings = { screen = RaneScreen.SETTINGS }
                )

                RaneScreen.CHAT -> ChatScreen {
                    screen = RaneScreen.HOME
                }

                RaneScreen.VOICE -> VoiceAssistantScreen {
                    screen = RaneScreen.HOME
                }

                RaneScreen.SETTINGS -> FeatureScreen(
                    title = "Settings",
                    message = "यहाँ R@NE AI की सेटिंग और नियंत्रण मिलेंगे।",
                    onBack = { screen = RaneScreen.HOME }
                )
            }
        }
    }
}


@Composable
private fun WelcomeScreen(onStart: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF10131C)).padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text("R@NE AI", color = Color.White, fontSize = 38.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(12.dp))
        Text("आपका AI सहायक", color = Color.LightGray, fontSize = 19.sp)
        Spacer(modifier = Modifier.height(8.dp))
        Text("एक साझा दिमाग, Android और Web के लिए", color = Color.LightGray, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = onStart, colors = ButtonDefaults.buttonColors(containerColor = purple)) {
            Text("शुरू करें")
        }
    }
}

@Composable
private fun DashboardScreen(
    onChat: () -> Unit,
    onVoice: () -> Unit,
    onSettings: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFF10131C)).padding(20.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text("R@NE AI", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(8.dp))
        Text("आपका स्वागत है", color = Color.LightGray, fontSize = 17.sp)
        Spacer(modifier = Modifier.height(28.dp))
        Button(onClick = onChat, modifier = Modifier.fillMaxWidth()) {
            Text("AI Chat")
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = onVoice, modifier = Modifier.fillMaxWidth()) {
            Text("Voice Assistant")
        }
        Spacer(modifier = Modifier.height(12.dp))
        Button(onClick = onSettings, modifier = Modifier.fillMaxWidth()) {
            Text("Settings")
        }
    }
}

@Composable
private fun FeatureScreen(
    title: String,
    message: String,
    onBack: () -> Unit
) {
    Column(modifier = Modifier.fillMaxSize().background(Color(0xFF10131C)).padding(20.dp)) {
        TextButton(onClick = onBack) { Text("← वापस", color = Color.White) }
        Spacer(modifier = Modifier.height(25.dp))
        Text(title, color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(15.dp))
        Text(message, color = Color.LightGray, fontSize = 16.sp)
    }
}

private fun requestRaneAI(messages: List<ChatMessage>, onResult: (String) -> Unit) {
    Thread {
        var connection: HttpURLConnection? = null
        try {
            val url = URL("https://rane-ai.prakash9602349402.workers.dev/api/chat")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 20000
                readTimeout = 30000
                doOutput = true
                setRequestProperty("Content-Type", "application/json")
            }
            val jsonMessages = JSONArray()
            jsonMessages.put(JSONObject().put("role", "system")
                .put("content", "आप R@NE AI हैं। हमेशा विनम्र हिंदी में उत्तर दें।"))
            messages.takeLast(18).forEach { message ->
                jsonMessages.put(JSONObject()
                    .put("role", if (message.isUser) "user" else "assistant")
                    .put("content", message.text))
            }
            val body = JSONObject().put("messages", jsonMessages).toString()
            connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val responseCode = connection.responseCode
            val stream = if (responseCode in 200..299) connection.inputStream
                else connection.errorStream
            val response = JSONObject(stream.bufferedReader().use { it.readText() })
            val answer = if (response.optBoolean("success"))
                response.optString("reply", "AI से जवाब नहीं मिला।")
            else response.optString("error", "AI अनुरोध असफल हुआ।")
            Handler(Looper.getMainLooper()).post { onResult(answer) }
        } catch (error: Exception) {
            Handler(Looper.getMainLooper()).post {
                onResult("कनेक्शन में समस्या: ${error.message ?: "फिर प्रयास करें।"}")
            }
        } finally {
            connection?.disconnect()
        }
    }.start()
}

