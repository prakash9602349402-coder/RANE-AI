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
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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
                onNameChange = { avatarName = it },
                onTypeChange = { avatarType = it },
                onColorChange = { avatarColor = it },
                onBack = { screen = "main" }
            )

            "wave" -> WaveStudio(
                settings = waveSettings,
                onSettingsChange = { waveSettings = it },
                onBack = { screen = "main" }
            )
        }
    }
}
