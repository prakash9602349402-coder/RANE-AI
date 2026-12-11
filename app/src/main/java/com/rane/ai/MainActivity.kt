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


