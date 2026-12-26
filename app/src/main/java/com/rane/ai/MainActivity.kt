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
@Composable
fun RaneMainContent(
    context: Context,
    scope: CoroutineScope,
    currentScreen: RaneScreen,
    onScreenChange: (RaneScreen) -> Unit,
    userId: String,
    onUserIdChange: (String) -> Unit,
    conversationId: String,
    onConversationIdChange: (String) -> Unit,
    messages: MutableList<RaneMessage>,
    inputText: String,
    onInputChange: (String) -> Unit,
    loading: Boolean,
    onLoadingChange: (Boolean) -> Unit,
    status: String,
    onStatusChange: (String) -> Unit,
    avatarProfile: AvatarProfile,
    onAvatarChange: (AvatarProfile) -> Unit,
    waveSettings: WaveSettings,
    onWaveSettingsChange: (WaveSettings) -> Unit,
    isListening: Boolean,
    onListeningChange: (Boolean) -> Unit,
    isSpeaking: Boolean,
    onSpeakingChange: (Boolean) -> Unit,
    voiceEnabled: Boolean,
    onVoiceEnabledChange: (Boolean) -> Unit,
    showAttachmentMenu: Boolean,
    onAttachmentMenuChange: (Boolean) -> Unit,
    selectedFileUri: Uri?,
    onFileSelected: (Uri?) -> Unit,
    recognizer: SpeechRecognizer?,
    onRecognizerChange: (SpeechRecognizer?) -> Unit,
    speechText: String,
    onSpeechTextChange: (String) -> Unit,
    tts: TextToSpeech?,
    onTtsChange: (TextToSpeech?) -> Unit,
    ttsReady: Boolean,
    onTtsReadyChange: (Boolean) -> Unit,
    history: List<RaneConversation>,
    onHistoryChange: (List<RaneConversation>) -> Unit,
    lazyListState: LazyListState
) {
    RaneSpeechRecognition(
        context = context,
        isListening = isListening,
        onListeningChange = onListeningChange,
        onResult = { recognizedText ->
            onSpeechTextChange(recognizedText)
            onInputChange(recognizedText)
        },
        onStatusChange = onStatusChange,
        onRecognizerChange = onRecognizerChange
    )
    
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(RaneCard)
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                text = "R@NE AI",
                color = RaneCyan,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.weight(1f))

            IconButton(
                onClick = {
                    onScreenChange(RaneScreen.HISTORY_STUDIO)
                }
            ) {
                Text("📚", fontSize = 22.sp)
            }

            IconButton(
                onClick = {
                    onScreenChange(RaneScreen.AVATAR_STUDIO)
                }
            ) {
                Text("🤖", fontSize = 22.sp)
            }

            IconButton(
                onClick = {
                    onScreenChange(RaneScreen.WAVE_STUDIO)
                }
            ) {
                Text("〰️", fontSize = 22.sp)
            }

            IconButton(
                onClick = {
                    onScreenChange(RaneScreen.GESTURE_STUDIO)
                }
            ) {
                Text("🖐️", fontSize = 22.sp)
            }
        }

        when (currentScreen) {

            RaneScreen.CHAT -> {

                Column(
                    modifier = Modifier.weight(1f)
                ) {

                    HorizontalSoundWaves(
                        settings = waveSettings,
                        active = isListening || isSpeaking || loading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                    )

                    LazyColumn(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp),
                        state = lazyListState,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = messages,
                            key = { it.timestamp }
                        ) { message ->
                            RaneMessageItem(message)
                        }
                    }

                    Text(
                        text = status,
                        color = RaneCyan,
                        fontSize = 12.sp,
                        modifier = Modifier.padding(10.dp)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {

                        RaneAttachmentPicker(
                            onFileSelected = onFileSelected,
                            onStatusChange = onStatusChange
                        )

                        OutlinedTextField(
                            value = inputText,
                            onValueChange = onInputChange,
                            modifier = Modifier.weight(1f),
                            placeholder = {
                                Text("अपना संदेश लिखें...")
                            },
                            maxLines = 4
                        )

                        Spacer(
                            modifier = Modifier.width(8.dp)
                        )                      
IconButton(
    onClick = {
        if (isListening) {
            onListeningChange(false)
            onStatusChange("माइक बंद है।")
        } else {
            onListeningChange(true)
            onStatusChange("माइक शुरू हो रहा है...")
        }
    }
) {
    Text(
        if (isListening) "🔴" else "🎤",
        fontSize = 23.sp
    )
}
Button(
                            onClick = {
                                val text = inputText.trim()

                                if (
                                    text.isNotEmpty() &&
                                    !loading &&
                                    userId.isNotBlank() &&
                                    conversationId.isNotBlank()
                                ) {
                                    onLoadingChange(true)

                                    messages.add(
                                        RaneMessage(
                                            role = "user",
                                            content = text
                                        )
                                    )

                                    onInputChange("")

                                    scope.launch {
                                
                                   onStatusChange(
                                            "R@NE AI जवाब तैयार कर रहा है..."
                                        )

                                        try {
                                            val reply = requestRaneAI(
                                                userId = userId,
                                                conversationId = conversationId,
                                                message = text
                                            )

                                            messages.add(
                                                RaneMessage(
                                                    role = "assistant",
                                                    content = reply
                                                )
                                            )
                                       speakRaneAI(
    tts = tts,
    text = reply,
    enabled = voiceEnabled,
    ready = ttsReady
)
                                        onStatusChange(
                                                "R@NE AI तैयार है"
                                            )

                                        } catch (e: Exception) {
                                            onStatusChange(
                                                "जवाब प्राप्त नहीं हुआ: ${
                                                    e.message ?: "नेटवर्क समस्या"
                                                }"
                                            )
                                        } finally {
                                            onLoadingChange(false)
                                        }
                                    }
                                } else if (
                                    userId.isBlank() ||
                                    conversationId.isBlank()
                                ) {
                                    onStatusChange(
                                        "चैट तैयार हो रही है, कृपया प्रतीक्षा करें।"
                                    )
                                }
                            },
                            enabled = inputText.isNotBlank() && !loading
                        ) {
                            Text("भेजें")
                        }
                    }
                }
            }

            RaneScreen.AVATAR_STUDIO -> {
                AvatarStudio(
                    profile = avatarProfile,
                    onProfileChange = onAvatarChange,
                    onBack = {
                        onScreenChange(RaneScreen.CHAT)
                    }
                )
            }

            RaneScreen.WAVE_STUDIO -> {
                WaveStudio(
                    settings = waveSettings,
                    onSettingsChange = onWaveSettingsChange,
                    onBack = {
                        onScreenChange(RaneScreen.CHAT)
                    }
                )
            }

            RaneScreen.HISTORY_STUDIO -> {
                HistoryStudio(
                    history = history,
                    onBack = {
                        onScreenChange(RaneScreen.CHAT)
                    },
                    onHistoryChange = onHistoryChange,
                    onConversationSelect = { selectedId ->
                        onConversationIdChange(selectedId)
                        onStatusChange("बातचीत चुनी गई: $selectedId")
                        onScreenChange(RaneScreen.CHAT)
                    }
                )
            }

            RaneScreen.GESTURE_STUDIO -> {
                RaneGestureStudio(
                    onBack = {
                        onScreenChange(RaneScreen.CHAT)
                    }
                )
            }
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            lazyListState.animateScrollToItem(
                messages.lastIndex
            )
        }
    }
}
