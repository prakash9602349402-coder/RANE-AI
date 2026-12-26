package com.rane.ai

import android.Manifest
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.net.Uri
import android.media.AudioManager
import android.media.ToneGenerator
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import android.provider.OpenableColumns
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import java.text.SimpleDateFormat
import java.util.Date
import java.util.UUID
private const val RANE_API =
    "https://rane-ai.prakash9602349402.workers.dev/api"

private val RaneBackground = Color(0xFF10131C)
private val RaneCard = Color(0xFF1B2030)
private val RanePurple = Color(0xFF6745AC)
private val RaneCyan = Color(0xFF35D6E8)

data class RaneMessage(
    val role: String,
    val content: String,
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
    val secondaryColor: Color = RanePurple,
    val height: Float = 220f,
    val speed: Float = 1f,
    val intensity: Float = 1f,
    val enabled: Boolean = true
)

data class RaneConversation(
    val id: String,
    val title: String,
    val updatedAt: Long = System.currentTimeMillis()
)

enum class RaneScreen {
    CHAT,
    AVATAR_STUDIO,
    WAVE_STUDIO,
    HISTORY_STUDIO,
    GESTURE_STUDIO
}

@Composable
fun RaneMessageItem(message: RaneMessage) {

    val isUser = message.role == "user"

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp),
        horizontalArrangement = if (isUser) {
            Arrangement.End
        } else {
            Arrangement.Start
        }
    ) {

        Card(
            modifier = Modifier.widthIn(max = 320.dp),
            shape = RoundedCornerShape(16.dp),
            colors = CardDefaults.cardColors(
                containerColor = if (isUser) {
                    RanePurple
                } else {
                    RaneCard
                }
            )
        ) {

            Column(
                modifier = Modifier.padding(12.dp)
            ) {

                Text(
                    text = if (isUser) {
                        "आप"
                    } else {
                        "R@NE AI"
                    },
                    color = RaneCyan,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(
                    modifier = Modifier.height(5.dp)
                )

                Text(
                    text = message.content,
                    color = Color.White,
                    fontSize = 15.sp
                )
            }
        }
    }
}
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.statusBarColor =
            android.graphics.Color.rgb(16, 19, 28)

        window.navigationBarColor =
            android.graphics.Color.rgb(16, 19, 28)

        setContent {
            RaneAIApp()
        }
    }
}
@Composable
fun RaneAIApp() {

    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var currentScreen by remember {
        mutableStateOf(RaneScreen.CHAT)
    }

val preferences = remember {
    context.getSharedPreferences(
        "RaneAI_Settings",
        Context.MODE_PRIVATE
    )
}

var userId by remember {
    mutableStateOf(
        preferences.getString("user_id", null)
            ?: createRaneUserId().also {
                preferences.edit()
                    .putString("user_id", it)
                    .apply()
            }
    )
}

var conversationId by remember {
    mutableStateOf(
        preferences.getString("conversation_id", null)
            ?: createRaneConversationId().also {
                preferences.edit()
                    .putString("conversation_id", it)
                    .apply()
            }
    )
}
    val messages = remember {
        mutableStateListOf<RaneMessage>()
    }

    var inputText by remember {
        mutableStateOf("")
    }

    var loading by remember {
        mutableStateOf(false)
    }

    var status by remember {
        mutableStateOf("R@NE AI तैयार हो रहा है...")
    }

    var avatarProfile by remember {
        mutableStateOf(AvatarProfile())
    }

    var waveSettings by remember {
        mutableStateOf(WaveSettings())
    }

    var isListening by remember {
        mutableStateOf(false)
    }

    var isSpeaking by remember {
        mutableStateOf(false)
    }

    var voiceEnabled by remember {
        mutableStateOf(true)
    }

    var showAttachmentMenu by remember {
        mutableStateOf(false)
    }

    var selectedFileUri by remember {
        mutableStateOf<Uri?>(null)
    }

    var recognizer by remember {
        mutableStateOf<SpeechRecognizer?>(null)
    }

    var speechText by remember {
        mutableStateOf("")
    }

    var tts by remember {
        mutableStateOf<TextToSpeech?>(null)
    }

    var ttsReady by remember {
        mutableStateOf(false)
    }

    var history by remember {
        mutableStateOf<List<RaneConversation>>(emptyList())
    }

    val lazyListState = rememberLazyListState()

DisposableEffect(Unit) {
    onDispose {
        recognizer?.destroy()
    }
}
    LaunchedEffect(Unit) {
        status = "R@NE AI तैयार है"
    }
MaterialTheme(
        colorScheme = darkColorScheme(
            primary = RanePurple,
            secondary = RaneCyan,
            background = RaneBackground,
            surface = RaneCard,
            onPrimary = Color.White,
            onBackground = Color.White,
            onSurface = Color.White
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = RaneBackground
        ) {
            RaneTextToSpeech(
    context = context,
    profile = avatarProfile,
    voiceEnabled = voiceEnabled,
    onSpeakingChange = { isSpeaking = it },
    onStatusChange = { status = it },
    onTtsChange = { tts = it },
    onReadyChange = { ttsReady = it }
)
            RaneMainContent(
                context = context,
                scope = scope,
                currentScreen = currentScreen,
                onScreenChange = {
                    currentScreen = it
                },
                userId = userId,
                onUserIdChange = {
                    userId = it
                },
                conversationId = conversationId,
                onConversationIdChange = {
                    conversationId = it
                },
                messages = messages,
                inputText = inputText,
                onInputChange = {
                    inputText = it
                },
                loading = loading,
                onLoadingChange = {
                    loading = it
                },
                status = status,
                onStatusChange = {
                    status = it
                },
                avatarProfile = avatarProfile,
                onAvatarChange = {
                    avatarProfile = it
                },
                waveSettings = waveSettings,
                onWaveSettingsChange = {
                    waveSettings = it
                },
                isListening = isListening,
                onListeningChange = {
                    isListening = it
                },
                isSpeaking = isSpeaking,
                onSpeakingChange = {
                    isSpeaking = it
                },
                voiceEnabled = voiceEnabled,
                onVoiceEnabledChange = {
                    voiceEnabled = it
                },
                showAttachmentMenu = showAttachmentMenu,
                onAttachmentMenuChange = {
                    showAttachmentMenu = it
                },
                selectedFileUri = selectedFileUri,
                onFileSelected = {
                    selectedFileUri = it
                },
                recognizer = recognizer,
                onRecognizerChange = {
                    recognizer = it
                },
                speechText = speechText,
                onSpeechTextChange = {
                    speechText = it
                },
                tts = tts,
                onTtsChange = {
                    tts = it
                },
                ttsReady = ttsReady,
                onTtsReadyChange = {
                    ttsReady = it
                },
                history = history,
                onHistoryChange = {
                    history = it
                },
                lazyListState = lazyListState
            )
        }
    }
}
