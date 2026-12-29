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
import android.media.AudioTrack
import android.media.AudioAttributes
import android.media.AudioFormat
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.exp
import kotlin.math.cos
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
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
import androidx.compose.foundation.lazy.grid.items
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
data class RaneChatResult(
    val reply: String,
    val conversationId: String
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
    GESTURE_STUDIO,
    SOUND_STUDIO
}
/** User-configurable sound controls for the adaptive R@NE AI sound engine. */
data class RaneSoundSettings(
    val masterEnabled: Boolean = true,
    val volume: Float = 0.35f,
    val typingEnabled: Boolean = true,
    val searchEnabled: Boolean = true,
    val processingEnabled: Boolean = true,
    val readyEnabled: Boolean = true,
    val errorEnabled: Boolean = true,
    val touchEnabled: Boolean = true,
    val ambientEnabled: Boolean = false
)

enum class RaneSoundType {
    TYPING, SEARCH, PROCESSING, READY, ERROR, TOUCH
}

/** Procedural audio: no extra audio files or downloads are required. */
object RaneSoundEngine {
    private const val SAMPLE_RATE = 22050
    private var activeTrack: AudioTrack? = null
    private var ambientTrack: AudioTrack? = null
    @Volatile private var generation = 0

    private fun enabled(type: RaneSoundType, settings: RaneSoundSettings): Boolean = when (type) {
        RaneSoundType.TYPING -> settings.typingEnabled
        RaneSoundType.SEARCH -> settings.searchEnabled
        RaneSoundType.PROCESSING -> settings.processingEnabled
        RaneSoundType.READY -> settings.readyEnabled
        RaneSoundType.ERROR -> settings.errorEnabled
        RaneSoundType.TOUCH -> settings.touchEnabled
    }

    @Synchronized
    fun play(
        context: Context,
        type: RaneSoundType,
        settings: RaneSoundSettings,
        speaking: Boolean = false
    ) {
        if (!settings.masterEnabled || !enabled(type, settings) || speaking) return
        generation += 1
        val currentGeneration = generation
        activeTrack?.let { old ->
            runCatching { old.stop() }
            runCatching { old.release() }
        }
        activeTrack = null
        val samples = createEffect(type)
        val track = createTrack(samples.size * 2)
        if (track == null) return
        track.setVolume(settings.volume.coerceIn(0f, 1f))
        activeTrack = track
        Thread {
            try {
                track.write(samples, 0, samples.size)
                if (currentGeneration == generation) {
                    track.play()
                    Thread.sleep((samples.size * 1000L / SAMPLE_RATE) + 80L)
                }
            } catch (_: Exception) {
            } finally {
                synchronized(this) {
                    if (activeTrack === track) activeTrack = null
                }
                runCatching { track.release() }
            }
        }.apply { name = "RaneSound-${type.name}"; isDaemon = true; start() }
    }

    @Synchronized
    fun startAmbient(context: Context, settings: RaneSoundSettings) {
        if (!settings.masterEnabled || !settings.ambientEnabled || ambientTrack != null) return
        val samples = createAmbient()
        val track = createTrack(samples.size * 2) ?: return
        try {
            track.setVolume((settings.volume * 0.22f).coerceIn(0f, 0.22f))
            track.write(samples, 0, samples.size)
            track.setLoopPoints(0, samples.size, -1)
            track.play()
            ambientTrack = track
        } catch (_: Exception) {
            runCatching { track.release() }
        }
    }

    @Synchronized
    fun stopAmbient() {
        ambientTrack?.let { track ->
            runCatching { track.pause() }
            runCatching { track.flush() }
            runCatching { track.stop() }
            runCatching { track.release() }
        }
        ambientTrack = null
    }

    @Synchronized
    fun stopAll() {
        generation += 1
        activeTrack?.let { track ->
            runCatching { track.stop() }
            runCatching { track.release() }
        }
        activeTrack = null
        stopAmbient()
    }

    private fun createTrack(bufferBytes: Int): AudioTrack? = try {
        AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setSampleRate(SAMPLE_RATE)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(bufferBytes.coerceAtLeast(4096))
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
    } catch (_: Exception) {
        null
    }

    private fun createEffect(type: RaneSoundType): ShortArray {
        val duration = when (type) {
            RaneSoundType.TYPING -> 0.075
            RaneSoundType.SEARCH -> 0.72
            RaneSoundType.PROCESSING -> 0.82
            RaneSoundType.READY -> 0.48
            RaneSoundType.ERROR -> 0.42
            RaneSoundType.TOUCH -> 0.22
        }
        val count = (SAMPLE_RATE * duration).toInt()
        return ShortArray(count) { index ->
            val t = index.toDouble() / SAMPLE_RATE
            val progress = index.toDouble() / count.coerceAtLeast(1)
            val envelope = when (type) {
                RaneSoundType.TYPING -> exp(-t * 42.0)
                RaneSoundType.SEARCH -> (1.0 - progress) * (0.55 + 0.45 * sin(progress * PI * 5).let { kotlin.math.abs(it) })
                RaneSoundType.PROCESSING -> (0.35 + 0.65 * kotlin.math.abs(sin(progress * PI * 4))) * (1.0 - progress * 0.35)
                RaneSoundType.READY -> (1.0 - progress).coerceAtLeast(0.0)
                RaneSoundType.ERROR -> (1.0 - progress) * (0.65 + 0.35 * kotlin.math.abs(sin(progress * PI * 7)))
                RaneSoundType.TOUCH -> (1.0 - progress) * (1.0 - progress)
            }
            val frequency = when (type) {
                RaneSoundType.TYPING -> 1250.0 + 180.0 * sin(t * 90.0)
                RaneSoundType.SEARCH -> 420.0 + 1150.0 * progress
                RaneSoundType.PROCESSING -> if (progress < 0.5) 310.0 + progress * 700.0 else 660.0 - progress * 280.0
                RaneSoundType.READY -> if (progress < 0.48) 660.0 else 880.0
                RaneSoundType.ERROR -> if (progress < 0.5) 260.0 else 185.0
                RaneSoundType.TOUCH -> 520.0 + 1250.0 * progress
            }
            val wave = sin(2.0 * PI * frequency * t)
            val overtone = sin(2.0 * PI * frequency * 1.51 * t) * 0.24
            ((wave + overtone) * envelope * 0.19 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }

    private fun createAmbient(): ShortArray {
        val duration = 2.0
        val count = (SAMPLE_RATE * duration).toInt()
        return ShortArray(count) { index ->
            val t = index.toDouble() / SAMPLE_RATE
            val swell = 0.55 + 0.45 * sin(2.0 * PI * 0.35 * t)
            val low = sin(2.0 * PI * (54.0 + 7.0 * sin(2.0 * PI * 0.18 * t)) * t)
            val shimmer = sin(2.0 * PI * 132.0 * t) * 0.18
            ((low + shimmer) * swell * 0.10 * Short.MAX_VALUE).toInt()
                .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
    }
}

private fun loadRaneSoundSettings(preferences: android.content.SharedPreferences) = RaneSoundSettings(
    masterEnabled = preferences.getBoolean("sound_master", true),
    volume = preferences.getFloat("sound_volume", 0.35f),
    typingEnabled = preferences.getBoolean("sound_typing", true),
    searchEnabled = preferences.getBoolean("sound_search", true),
    processingEnabled = preferences.getBoolean("sound_processing", true),
    readyEnabled = preferences.getBoolean("sound_ready", true),
    errorEnabled = preferences.getBoolean("sound_error", true),
    touchEnabled = preferences.getBoolean("sound_touch", true),
    ambientEnabled = preferences.getBoolean("sound_ambient", false)
)
private fun saveRaneSoundSettings(
    preferences: android.content.SharedPreferences,
    settings: RaneSoundSettings
) {
    preferences.edit()
        .putBoolean("sound_master", settings.masterEnabled)
        .putFloat("sound_volume", settings.volume)
        .putBoolean("sound_typing", settings.typingEnabled)
        .putBoolean("sound_search", settings.searchEnabled)
        .putBoolean("sound_processing", settings.processingEnabled)
        .putBoolean("sound_ready", settings.readyEnabled)
        .putBoolean("sound_error", settings.errorEnabled)
        .putBoolean("sound_touch", settings.touchEnabled)
        .putBoolean("sound_ambient", settings.ambientEnabled)
        .apply()
}

private enum class RaneTouchMode { RIPPLE, HACKING_SCAN }

private data class RaneTouchEffect(
    val id: Long,
    val position: Offset,
    val mode: RaneTouchMode
)

@Composable
private fun RaneCyberTouchOverlay(
    effect: RaneTouchEffect?,
    onFinished: (Long) -> Unit
) {
    val progress = remember { Animatable(1f) }

    LaunchedEffect(effect?.id) {
        val active = effect ?: return@LaunchedEffect
        progress.snapTo(0f)
        progress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 850, easing = LinearEasing)
        )
        onFinished(active.id)
    }

    Canvas(modifier = Modifier.fillMaxSize()) {
        val active = effect ?: return@Canvas
        val p = progress.value.coerceIn(0f, 1f)
        val maxRadius = kotlin.math.max(size.width, size.height) * 0.42f
        val center = active.position
        val fade = (1f - p).coerceIn(0f, 1f)

        if (active.mode == RaneTouchMode.RIPPLE) {
            repeat(3) { index ->
                val ringProgress = (p - index * 0.16f).coerceIn(0f, 1f)
                val radius = 12f + maxRadius * ringProgress
                drawCircle(
                    color = RaneCyan.copy(alpha = fade * (0.72f - index * 0.14f)),
                    radius = radius,
                    center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = (3.2f - index * 0.55f).coerceAtLeast(1f)
                    )
                )
            }
            drawCircle(
                color = RanePurple.copy(alpha = fade * 0.55f),
                radius = 7f + p * 24f,
                center = center,
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5f)
            )
        } else {
            val radius = 18f + maxRadius * p
            repeat(3) { index ->
                drawCircle(
                    color = (if (index % 2 == 0) RanePurple else RaneCyan)
                        .copy(alpha = fade * 0.78f),
                    radius = radius * (0.48f + index * 0.26f),
                    center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = if (index == 1) 2.8f else 1.4f
                    )
                )
            }
val scanRadius = radius * 0.92f
            repeat(12) { index ->
                val angle = (index * 30.0 + p * 720.0) * PI / 180.0
                val inner = scanRadius * 0.68f
                drawLine(
                    color = (if (index % 2 == 0) RaneCyan else RanePurple)
                        .copy(alpha = fade * 0.85f),
                    start = Offset(
                        center.x + (cos(angle) * inner).toFloat(),
                        center.y + (sin(angle) * inner).toFloat()
                    ),
                    end = Offset(
                        center.x + (cos(angle) * scanRadius).toFloat(),
                        center.y + (sin(angle) * scanRadius).toFloat()
                    ),
                    strokeWidth = 2f
                )
            }
            drawCircle(
                color = RaneCyan.copy(alpha = fade),
                radius = 5f + 9f * (1f - p),
                center = center
            )
        }
    }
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
        preferences.getString("conversation_id", "") ?: ""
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

    var soundSettings by remember {
        mutableStateOf(loadRaneSoundSettings(preferences))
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
        RaneSoundEngine.stopAll()
    }
}
    LaunchedEffect(loading, isSpeaking, currentScreen, soundSettings) {
        if (loading && !isSpeaking && currentScreen == RaneScreen.CHAT) {
            RaneSoundEngine.startAmbient(context, soundSettings)
        } else {
            RaneSoundEngine.stopAmbient()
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
    preferences.edit()
        .putString("conversation_id", it)
        .apply()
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
                soundSettings = soundSettings,
                onSoundSettingsChange = {
                    soundSettings = it
                    saveRaneSoundSettings(preferences, it)
                    if (!it.masterEnabled) {
                        RaneSoundEngine.stopAll()
                    } else if (!it.ambientEnabled) {
                        RaneSoundEngine.stopAmbient()
                    }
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
    soundSettings: RaneSoundSettings,
    onSoundSettingsChange: (RaneSoundSettings) -> Unit,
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
    var touchEffect by remember { mutableStateOf<RaneTouchEffect?>(null) }
    var touchCounter by remember { mutableLongStateOf(0L) }
    var lastTouchPosition by remember { mutableStateOf(Offset.Zero) }

    fun triggerHackingScan() {
        touchCounter += 1L
        touchEffect = RaneTouchEffect(
            id = touchCounter,
            position = lastTouchPosition,
            mode = RaneTouchMode.HACKING_SCAN
        )
    }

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
    
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val down = event.changes.firstOrNull {
                            it.pressed && !it.previousPressed
                        }
                        if (down != null) {
                            lastTouchPosition = down.position
                            touchCounter += 1L
                            touchEffect = RaneTouchEffect(
                                id = touchCounter,
                                position = down.position,
                                mode = RaneTouchMode.RIPPLE
                            )
                        }
                    }
                }
            }
    ) {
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
                    RaneSoundEngine.play(context, RaneSoundType.TOUCH, soundSettings, isSpeaking)
                    triggerHackingScan()
                    onScreenChange(RaneScreen.HISTORY_STUDIO)
                }
            ) {
                Text("📚", fontSize = 22.sp)
            }

            IconButton(
                onClick = {
                    RaneSoundEngine.play(context, RaneSoundType.TOUCH, soundSettings, isSpeaking)
                    triggerHackingScan()
                    onScreenChange(RaneScreen.AVATAR_STUDIO)
                }
            ) {
                Text("🤖", fontSize = 22.sp)
            }

            IconButton(
                onClick = {
                    RaneSoundEngine.play(context, RaneSoundType.TOUCH, soundSettings, isSpeaking)
                    triggerHackingScan()
                    onScreenChange(RaneScreen.WAVE_STUDIO)
                }
            ) {
                Text("〰️", fontSize = 22.sp)
            }

            IconButton(
                onClick = {
                    RaneSoundEngine.play(context, RaneSoundType.TOUCH, soundSettings, isSpeaking)
                    triggerHackingScan()
                    onScreenChange(RaneScreen.GESTURE_STUDIO)
                }
            ) {
                Text("🖐️", fontSize = 22.sp)
            }

            IconButton(
                onClick = {
                    RaneSoundEngine.play(context, RaneSoundType.TOUCH, soundSettings, isSpeaking)
                    triggerHackingScan()
                    onScreenChange(RaneScreen.SOUND_STUDIO)
                }
            ) {
                Text("🔊", fontSize = 22.sp)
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
                            onValueChange = { newText ->
                                if (newText.length > inputText.length) {
                                    RaneSoundEngine.play(context, RaneSoundType.TYPING, soundSettings, isSpeaking)
                                }
                                onInputChange(newText)
                            },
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
                                    RaneSoundEngine.play(context, RaneSoundType.PROCESSING, soundSettings, isSpeaking)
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
                                            RaneSoundEngine.stopAmbient()
                                            RaneSoundEngine.play(context, RaneSoundType.READY, soundSettings, isSpeaking)
                                            if (voiceEnabled && ttsReady) delay(520)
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
                                            RaneSoundEngine.play(context, RaneSoundType.ERROR, soundSettings, isSpeaking)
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

            RaneScreen.SOUND_STUDIO -> {
                RaneSoundStudio(
                    settings = soundSettings,
                    onSettingsChange = onSoundSettingsChange,
                    onBack = { onScreenChange(RaneScreen.CHAT) }
                )
            }
        }
      }
      RaneCyberTouchOverlay(
          effect = touchEffect,
          onFinished = { finishedId ->
              if (touchEffect?.id == finishedId) touchEffect = null
          }
      )
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            lazyListState.animateScrollToItem(
                messages.lastIndex
            )
        }
    }
}
@Composable
fun RaneSoundStudio(
    settings: RaneSoundSettings,
    onSettingsChange: (RaneSoundSettings) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← वापस") }
            Spacer(Modifier.weight(1f))
            Text("SOUND STUDIO", color = RaneCyan, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(12.dp))
        Text("Intelligent Adaptive Sound System", color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Text("ध्वनियाँ डिवाइस पर ही बनती हैं। अतिरिक्त ऑडियो फ़ाइल डाउनलोड नहीं होगी।", color = Color.Gray, fontSize = 12.sp)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Master Sound", color = Color.White)
                Text("सभी ध्वनियों को चालू या बंद करें", color = Color.Gray, fontSize = 12.sp)
            }
            Switch(checked = settings.masterEnabled, onCheckedChange = { onSettingsChange(settings.copy(masterEnabled = it)) })
        }
        Text("Volume: ${(settings.volume * 100).toInt()}%", color = RaneCyan)
        Slider(value = settings.volume, onValueChange = { onSettingsChange(settings.copy(volume = it)) }, valueRange = 0f..1f)
        OutlinedButton(
            onClick = { RaneSoundEngine.play(context, RaneSoundType.READY, settings) },
            modifier = Modifier.fillMaxWidth(),
            enabled = settings.masterEnabled && settings.readyEnabled
        ) { Text("▶ ध्वनि जाँचें") }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { RaneSoundEngine.play(context, RaneSoundType.SEARCH, settings) },
                enabled = settings.masterEnabled && settings.searchEnabled,
                modifier = Modifier.weight(1f)
            ) { Text("📡 Radar Test") }
            OutlinedButton(
                onClick = { RaneSoundEngine.play(context, RaneSoundType.PROCESSING, settings) },
                enabled = settings.masterEnabled && settings.processingEnabled,
                modifier = Modifier.weight(1f)
            ) { Text("⚡ Hacking Test") }
        }
        Divider(color = RanePurple.copy(alpha = 0.5f))
        Text("Sound Categories", color = RaneCyan, fontWeight = FontWeight.Bold)
        RaneSoundToggle("⌨️ Mechanical Typing", settings.typingEnabled) { onSettingsChange(settings.copy(typingEnabled = it)) }
        RaneSoundToggle("📡 Radar Search", settings.searchEnabled) { onSettingsChange(settings.copy(searchEnabled = it)) }
        RaneSoundToggle("⚡ Hacking / Processing", settings.processingEnabled) { onSettingsChange(settings.copy(processingEnabled = it)) }
        RaneSoundToggle("✦ Response Ready", settings.readyEnabled) { onSettingsChange(settings.copy(readyEnabled = it)) }
        RaneSoundToggle("⚠️ Error Alert", settings.errorEnabled) { onSettingsChange(settings.copy(errorEnabled = it)) }
        RaneSoundToggle("◎ Touch Feedback", settings.touchEnabled) { onSettingsChange(settings.copy(touchEnabled = it)) }
        Divider(color = RanePurple.copy(alpha = 0.5f))
        RaneSoundToggle("🌌 Space Ambience (केवल Processing के समय)", settings.ambientEnabled) { onSettingsChange(settings.copy(ambientEnabled = it)) }
        Text("AI बोलते समय Space Ambience अपने-आप रुकता है। एक समय में एक मुख्य इफेक्ट चलाया जाता है।", color = Color.Gray, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp, bottom = 20.dp))
    }
}
   @Composable
private fun RaneSoundToggle(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(title, color = Color.White, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
fun RaneSpeechRecognition(
    context: Context,
    isListening: Boolean,
    onListeningChange: (Boolean) -> Unit,
    onResult: (String) -> Unit,
    onStatusChange: (String) -> Unit,
    onRecognizerChange: (SpeechRecognizer?) -> Unit
) {
    val speechPermissionLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                onStatusChange("माइक की अनुमति मिल गई है।")
                onListeningChange(true)
            } else {
                onStatusChange("माइक की अनुमति आवश्यक है।")
                onListeningChange(false)
            }
        }

    val recognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }

    DisposableEffect(recognizer) {
        onRecognizerChange(recognizer)

        recognizer?.setRecognitionListener(
            object : RecognitionListener {

                override fun onReadyForSpeech(params: Bundle?) {
                    onStatusChange("सुन रहा हूँ...")
                }

                override fun onBeginningOfSpeech() {
                    onStatusChange("आप बोलिए...")
                }

                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    onListeningChange(false)
                }

                override fun onError(error: Int) {
                    onListeningChange(false)
                    onStatusChange("आवाज़ पहचानने में समस्या हुई।")
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )

                    val spokenText = matches?.firstOrNull()

                    if (!spokenText.isNullOrBlank()) {
                        onResult(spokenText)
                        onStatusChange("आवाज़ प्राप्त हुई।")
                    } else {
                        onStatusChange("आवाज़ समझ नहीं आई।")
                    }

                    onListeningChange(false)
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val matches = partialResults?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )

                    val partialText = matches?.firstOrNull()

                    if (!partialText.isNullOrBlank()) {
                        onStatusChange("सुन रहा हूँ: $partialText")
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) {}
            }
        )

        onDispose {
            recognizer?.cancel()
            recognizer?.destroy()
            onRecognizerChange(null)
        }
    }

    LaunchedEffect(isListening, recognizer) {
        if (isListening) {
            val permissionGranted =
                ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.RECORD_AUDIO
                ) == PackageManager.PERMISSION_GRANTED

            if (!permissionGranted) {
                onListeningChange(false)
                speechPermissionLauncher.launch(
                    Manifest.permission.RECORD_AUDIO
                )
            } else if (recognizer == null) {
                onListeningChange(false)
                onStatusChange(
                    "इस डिवाइस में Speech Recognition उपलब्ध नहीं है।"
                )
            } else {
                val intent = Intent(
                    RecognizerIntent.ACTION_RECOGNIZE_SPEECH
                ).apply {
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                        RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                    )
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE,
                        Locale("hi", "IN").toLanguageTag()
                    )
                    putExtra(
                        RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                        Locale("hi", "IN").toLanguageTag()
                    )
                    putExtra(
                        RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                        true
                    )
                    putExtra(
                        RecognizerIntent.EXTRA_MAX_RESULTS,
                        3
                    )
                }

                try {
                    recognizer.startListening(intent)
                } catch (e: Exception) {
                    onListeningChange(false)
                    onStatusChange("माइक शुरू नहीं हो पाया।")
                }
            }
        } else {
            recognizer?.cancel()
        }
    }
}                
@Composable
fun RaneTextToSpeech(
    context: Context,
    profile: AvatarProfile,
    voiceEnabled: Boolean,
    onSpeakingChange: (Boolean) -> Unit,
    onStatusChange: (String) -> Unit,
    onTtsChange: (TextToSpeech?) -> Unit,
    onReadyChange: (Boolean) -> Unit
) {

    var ttsInstance by remember {
        mutableStateOf<TextToSpeech?>(null)
    }

    var ready by remember {
        mutableStateOf(false)
    }
DisposableEffect(context, profile.language) {

        var engine: TextToSpeech? = null

        val textToSpeech = TextToSpeech(context) { result ->

            if (result == TextToSpeech.SUCCESS) {

                val selectedLocale = when (
    profile.language.lowercase()
) {
    "hindi" -> Locale("hi", "IN")
    "english" -> Locale("en", "IN")
    "marwari" -> Locale("mwr", "IN")
    "rajasthani" -> Locale("raj", "IN")
    "marathi" -> Locale("mr", "IN")
    "gujarati" -> Locale("gu", "IN")
    "punjabi" -> Locale("pa", "IN")
    "bengali" -> Locale("bn", "IN")
    "tamil" -> Locale("ta", "IN")
    "telugu" -> Locale("te", "IN")
    "kannada" -> Locale("kn", "IN")
    "malayalam" -> Locale("ml", "IN")
    "odia" -> Locale("or", "IN")
    "assamese" -> Locale("as", "IN")
    else -> Locale("hi", "IN")
}
val languageResult =
engine?.setLanguage(selectedLocale)

                if (
                    languageResult !=
                    TextToSpeech.LANG_MISSING_DATA &&
                    languageResult !=
                    TextToSpeech.LANG_NOT_SUPPORTED
                ) {
                    
engine?.setPitch(profile.voicePitch)
engine?.setSpeechRate(profile.voiceSpeed)

                    ready = true
                    onReadyChange(true)

                    onStatusChange("PICASSU की आवाज़ तैयार है।")

                } else {
onStatusChange(
    "${profile.language} Voice Data उपलब्ध नहीं है।"
)
                }

            } else {

                onReadyChange(false)

                onStatusChange(
                    "Text-to-Speech शुरू नहीं हो पाया।"
                )
            }
        }

        engine = textToSpeech
        ttsInstance = textToSpeech

        onTtsChange(textToSpeech)

        textToSpeech.setOnUtteranceProgressListener(
            object : android.speech.tts.UtteranceProgressListener() {

                override fun onStart(utteranceId: String?) {
                    onSpeakingChange(true)
                }

                override fun onDone(utteranceId: String?) {
                    onSpeakingChange(false)
                }

                override fun onError(utteranceId: String?) {
                    onSpeakingChange(false)
                    onStatusChange("आवाज़ सुनाने में समस्या हुई।")
                }
            }
        )

        onDispose {

            textToSpeech.stop()
            textToSpeech.shutdown()

            ttsInstance = null
            ready = false

            onTtsChange(null)
            onReadyChange(false)
            onSpeakingChange(false)
        }
    }

    LaunchedEffect(
    profile.voicePitch,
    profile.voiceSpeed,
    ready,
    voiceEnabled
) {
    if (ready) {
        ttsInstance?.setPitch(profile.voicePitch)
        ttsInstance?.setSpeechRate(profile.voiceSpeed)

        if (!voiceEnabled) {
            ttsInstance?.stop()
            onSpeakingChange(false)
        }
    }
    }
}

fun speakRaneAI(
    tts: TextToSpeech?,
    text: String,
    enabled: Boolean,
    ready: Boolean
) {

    if (!enabled || !ready || text.isBlank()) {
        return
    }

    val cleanText = cleanRaneSpeechText(text)

    if (cleanText.isBlank()) {
        return
    }

    tts?.speak(
        cleanText,
        TextToSpeech.QUEUE_FLUSH,
        null,
        "RANE_AI_RESPONSE"
    )
}
data class BuiltInAvatar(
    val name: String,
    val type: String,
    val gender: String,
    val ageGroup: String,
    val emoji: String
)
val builtInAvatars = listOf(
  BuiltInAvatar("PICASSU", "Robot", "Male", "Young Adult", "🤖"),
    BuiltInAvatar("ROBO-X", "Robot", "Male", "Child", "🦾"),
    BuiltInAvatar("ROBO-GIRL", "Robot", "Female", "Young Adult", "🤖"),
    BuiltInAvatar("ROBO-ELDER", "Robot", "Male", "Elderly", "🧓"),

    BuiltInAvatar("HUMAN-1", "Human", "Male", "Young Adult", "👨"),
    BuiltInAvatar("HUMAN-2", "Human", "Female", "Young Adult", "👩"),
    BuiltInAvatar("HUMAN-3", "Human", "Male", "Child", "👦"),
    BuiltInAvatar("HUMAN-4", "Human", "Female", "Child", "👧"),
    BuiltInAvatar("HUMAN-5", "Human", "Male", "Elderly", "👴"),
    BuiltInAvatar("HUMAN-6", "Human", "Female", "Elderly", "👵"),

    BuiltInAvatar("HYBRID-1", "Hybrid", "Male", "Young Adult", "🧑‍🚀"),
    BuiltInAvatar("HYBRID-2", "Hybrid", "Female", "Young Adult", "👩‍🚀"),
    BuiltInAvatar("HYBRID-3", "Hybrid", "Male", "Child", "🤖"),
    BuiltInAvatar("HYBRID-4", "Hybrid", "Female", "Child", "🤖"),
    BuiltInAvatar("HYBRID-5", "Hybrid", "Male", "Elderly", "🧔"),
    BuiltInAvatar("HYBRID-6", "Hybrid", "Female", "Elderly", "👩‍🦳"),

    BuiltInAvatar("CARTOON-1", "Cartoon", "Male", "Young Adult", "🧑"),
    BuiltInAvatar("CARTOON-2", "Cartoon", "Female", "Young Adult", "👩"),
    BuiltInAvatar("CARTOON-3", "Cartoon", "Male", "Child", "👦"),
    BuiltInAvatar("CARTOON-4", "Cartoon", "Female", "Child", "👧"),
    BuiltInAvatar("CARTOON-5", "Cartoon", "Male", "Elderly", "👴"),
    BuiltInAvatar("CARTOON-6", "Cartoon", "Female", "Elderly", "👵"),

    BuiltInAvatar("HYBRID-7", "Hybrid", "Male", "Young Adult", "🦾"),
    BuiltInAvatar("HYBRID-8", "Hybrid", "Female", "Young Adult", "🦿")
)
@Composable
fun AvatarStudio(
    profile: AvatarProfile,
    onProfileChange: (AvatarProfile) -> Unit,
    onBack: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {

            TextButton(onClick = onBack) {
                Text("← वापस")
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                "AVATAR STUDIO",
                color = RaneCyan,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "🤖",
            fontSize = 80.sp
        )

        Text(
            text = profile.name,
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            "Built-in Avatars",
            color = RaneCyan,
            fontSize = 18.sp
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(3),
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp),
            contentPadding = PaddingValues(6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {

            items(builtInAvatars) { avatar ->

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            onProfileChange(
                                profile.copy(
                                    name = avatar.name,
                                    type = avatar.type,
                                    gender = avatar.gender,
                                    ageGroup = avatar.ageGroup
                                )
                            )
                        },
                    colors = CardDefaults.cardColors(
                        containerColor = if (
                            profile.name == avatar.name
                        ) {
                            RanePurple
                        } else {
                            RaneCard
                        }
                    )
                ) {

                    Column(
                        modifier = Modifier.padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {

                        Text(
                            avatar.emoji,
                            fontSize = 30.sp
                        )

                        Text(
                            avatar.name,
                            color = Color.White,
                            fontSize = 11.sp
                        )
                    }
                }
            }
        }
      Spacer(modifier = Modifier.height(20.dp))

        OutlinedTextField(
            value = profile.name,
            onValueChange = {
                onProfileChange(profile.copy(name = it))
            },
            label = { Text("Avatar का नाम") },
            modifier = Modifier.fillMaxWidth()
        )

        Text(
            "Personality",
            color = RaneCyan,
            modifier = Modifier.padding(top = 12.dp)
        )

        RaneOptionSelector(
            label = "व्यक्तित्व",
            selected = profile.personality,
            options = listOf(
                "Serious",
                "Friendly",
                "Professional",
                "Funny",
                "Calm"
            ),
            onSelected = {
                onProfileChange(profile.copy(personality = it))
            }
        )

        Text(
            "Voice Language",
            color = RaneCyan,
            modifier = Modifier.padding(top = 12.dp)
        )

        RaneOptionSelector(
            label = "भाषा",
            selected = profile.language,
            options = listOf(
                "Hindi",
                "English",
                "Marwari",
                "Rajasthani",
                "Gujarati",
                "Punjabi",
                "Bengali",
                "Tamil",
                "Telugu",
                "Kannada",
                "Malayalam",
                "Odia",
                "Assamese",
                "Marathi"
            ),
            onSelected = {
                onProfileChange(profile.copy(language = it))
            }
        )

        Text(
            "Voice Pitch",
            color = Color.White
        )

        Slider(
            value = profile.voicePitch,
            onValueChange = {
                onProfileChange(profile.copy(voicePitch = it))
            },
            valueRange = 0.5f..2.0f
        )

        Text(
            "Voice Speed",
            color = Color.White
        )

        Slider(
            value = profile.voiceSpeed,
            onValueChange = {
                onProfileChange(profile.copy(voiceSpeed = it))
            },
            valueRange = 0.5f..2.0f
        )
    }
}
@Composable
fun RaneOptionSelector(
    label: String,
    selected: String,
    options: List<String>,
    onSelected: (String) -> Unit
) {

    var expanded by remember {
        mutableStateOf(false)
    }

    Box(
        modifier = Modifier.fillMaxWidth()
    ) {

        OutlinedButton(
            onClick = {
                expanded = true
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("$label: $selected")
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
            }
        ) {

            options.forEach { option ->

                DropdownMenuItem(
                    text = {
                        Text(option)
                    },
                    onClick = {
                        onSelected(option)
                        expanded = false
                    }
                )
            }
        }
    }
}
@Composable
fun WaveStudio(
    settings: WaveSettings,
    onSettingsChange: (WaveSettings) -> Unit,
    onBack: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {

            TextButton(onClick = onBack) {
                Text("← वापस")
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                "WAVE STUDIO",
                color = RaneCyan,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        HorizontalSoundWaves(
            settings = settings,
            active = true,
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
        )

        Spacer(modifier = Modifier.height(24.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                "Animated Waves",
                color = Color.White
            )

            Spacer(modifier = Modifier.weight(1f))

            Switch(
                checked = settings.enabled,
                onCheckedChange = {
                    onSettingsChange(
                        settings.copy(enabled = it)
                    )
                }
            )
        }

        Text(
            "Wave Speed",
            color = RaneCyan
        )

        Slider(
            value = settings.speed,
            onValueChange = {
                onSettingsChange(
                    settings.copy(speed = it)
                )
            },
            valueRange = 0.2f..3f
        )

        Text(
            "Wave Intensity",
            color = RaneCyan
        )

        Slider(
            value = settings.intensity,
            onValueChange = {
                onSettingsChange(
                    settings.copy(intensity = it)
                )
            },
            valueRange = 0.2f..2f
        )

        Text(
            "Wave Height",
            color = RaneCyan
        )

        Slider(
            value = settings.height,
            onValueChange = {
                onSettingsChange(
                    settings.copy(height = it)
                )
            },
            valueRange = 100f..300f
        )

        Text(
            "Wave Colors",
            color = RaneCyan
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            listOf(
                Color(0xFF35D6E8),
                Color(0xFF6745AC),
                Color(0xFF00E676),
                Color(0xFFFF9800),
                Color(0xFFFF4081),
                Color.White
            ).forEach { color ->

                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (settings.color == color) 3.dp else 1.dp,
                            color = Color.White,
                            shape = CircleShape
                        )
                        .clickable {
                            onSettingsChange(
                                settings.copy(color = color)
                            )
                        }
                )
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            "Secondary Color",
            color = RaneCyan
        )

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {

            listOf(
                Color(0xFF6745AC),
                Color(0xFF35D6E8),
                Color(0xFFFF4081),
                Color(0xFFFFC107),
                Color(0xFF00E676)
            ).forEach { color ->

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(color)
                        .border(
                            width = if (
                                settings.secondaryColor == color
                            ) 3.dp else 1.dp,
                            color = Color.White,
                            shape = CircleShape
                        )
                        .clickable {
                            onSettingsChange(
                                settings.copy(
                                    secondaryColor = color
                                )
                            )
                        }
                )
            }
        }
    }
}
@Composable
fun HorizontalSoundWaves(
    settings: WaveSettings,
    active: Boolean,
    modifier: Modifier = Modifier.height(220.dp)
) {

    val infiniteTransition = rememberInfiniteTransition(
        label = "RaneWaveAnimation"
    )

    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (2500 / settings.speed)
                    .toInt()
                    .coerceAtLeast(300),
                easing = LinearEasing
            )
        ),
        label = "RaneWavePhase"
    )

    Canvas(
        modifier = modifier
    ) {

        if (!settings.enabled) {
            return@Canvas
        }

        val centerY = size.height / 2f
        val width = size.width

        val amplitude = if (active) {
            35f * settings.intensity
        } else {
            8f
        }

        val colors = listOf(
            settings.color,
            settings.secondaryColor,
            settings.color.copy(alpha = 0.55f)
        )

        colors.forEachIndexed { index, color ->

            val path = Path()

            val offset = index * 1.2f

            for (x in 0..width.toInt() step 3) {

                val normalizedX = x / width

                val envelope = kotlin.math.sin(
                    normalizedX * Math.PI
                ).toFloat()

                val wave = kotlin.math.sin(
                    normalizedX * 12.0 +
                        phase +
                        offset
                ).toFloat()

                val secondaryWave = kotlin.math.sin(
                    normalizedX * 24.0 -
                        phase * 0.6f
                ).toFloat()

                val y = centerY +
                    (wave * 0.75f + secondaryWave * 0.25f) *
                    amplitude *
                    envelope

                if (x == 0) {
                    path.moveTo(x.toFloat(), y)
                } else {
                    path.lineTo(x.toFloat(), y)
                }
            }

            drawPath(
                path = path,
                color = color,
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 2.5f + index
                )
            )
        }
    }
}
@Composable
fun HistoryStudio(
    history: List<RaneConversation>,
    onBack: () -> Unit,
    onHistoryChange: (List<RaneConversation>) -> Unit = {},
    onConversationSelect: (String) -> Unit = {}
) {

    var showDeleteDialog by remember {
        mutableStateOf(false)
    }

    var selectedConversation by remember {
        mutableStateOf<RaneConversation?>(null)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(16.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {

            TextButton(onClick = onBack) {
                Text("← वापस")
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                "HISTORY STUDIO",
                color = RaneCyan,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            "आपकी पुरानी बातचीत",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        if (history.isEmpty()) {

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {

                Text(
                    "अभी कोई पुरानी बातचीत उपलब्ध नहीं है।",
                    color = Color.Gray
                )
            }

        } else {
       LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {

                items(
                    items = history,
                    key = { it.id }
                ) { conversation ->

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                selectedConversation = conversation
                                onConversationSelect(conversation.id)
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = RaneCard
                        )
                    ) {

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {

                            Column(
                                modifier = Modifier.weight(1f)
                            ) {

                                Text(
                                    conversation.title,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )

                                Text(
                                    "ID: ${conversation.id}",
                                    color = Color.Gray,
                                    fontSize = 11.sp
                                )
                            }

                            IconButton(
                                onClick = {
                                    selectedConversation = conversation
                                    showDeleteDialog = true
                                }
                            ) {
                                Text("🗑️")
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = {
                    showDeleteDialog = true
                    selectedConversation = null
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("सभी History हटाएँ")
            }
        }
    }

    if (showDeleteDialog) {

        AlertDialog(
            onDismissRequest = {
                showDeleteDialog = false
            },
            title = {
                Text("History हटाएँ?")
            },
            text = {
                Text(
                    if (selectedConversation == null) {
                        "क्या आप पूरी बातचीत सूची हटाना चाहते हैं?"
                    } else {
                        "क्या आप यह बातचीत हटाना चाहते हैं?"
                    }
                )
            },
            confirmButton = {

                TextButton(
                    onClick = {

                        val updatedHistory =
                            if (selectedConversation == null) {
                                emptyList()
                            } else {
                                history.filter {
                                    it.id != selectedConversation?.id
                                }
                            }

                        onHistoryChange(updatedHistory)

                        selectedConversation = null
                        showDeleteDialog = false
                    }
                ) {
                    Text("हटाएँ")
                }
            },
            dismissButton = {

                TextButton(
                    onClick = {
                        showDeleteDialog = false
                    }
                ) {
                    Text("रद्द करें")
                }
            }
        )
    }
}
data class RaneGestureSpec(
    val group: String,
    val gesture: String,
    val action: String
)
private val raneGestureSpecs = listOf(
    RaneGestureSpec("हाथ", "👍", "Like / पसंद / स्वीकृति"),
    RaneGestureSpec("हाथ", "👋", "अस्वीकार / Reject"),
    RaneGestureSpec("हाथ", "✋", "R@NE AI सक्रिय करें"),
    RaneGestureSpec("हाथ", "✊", "वर्तमान क्रिया रोकें / Pause"),
    RaneGestureSpec("हाथ", "✌️", "अगला विकल्प"),
    RaneGestureSpec("हाथ", "☝️", "विकल्प की ओर संकेत"),
    RaneGestureSpec("हाथ", "👌", "पुष्टि / Confirm"),
    RaneGestureSpec("हाथ", "🤏", "Click / Select"),
    RaneGestureSpec("हाथ", "🤘", "Voice Assistant सक्रिय करें"),
    RaneGestureSpec("हाथ", "🖐️", "Control Center खोलें"),
    RaneGestureSpec("हाथ", "👉", "अगला पैनल"),
    RaneGestureSpec("हाथ", "👈", "पिछला पैनल"),
    RaneGestureSpec("हाथ", "👇", "नीचे स्क्रॉल"),
    RaneGestureSpec("हाथ", "☝️⬆️", "ऊपर स्क्रॉल"),
    RaneGestureSpec("सिर", "सिर ऊपर/नीचे", "हाँ / Yes"),
    RaneGestureSpec("सिर", "सिर दाएँ/बाएँ", "नहीं / No"),
    RaneGestureSpec("आँख", "दाएँ देखना", "अगली स्क्रीन"),
    RaneGestureSpec("आँख", "बाएँ देखना", "पिछली स्क्रीन"),
    RaneGestureSpec("आँख", "ऊपर देखना", "Search Board खोलें"),
    RaneGestureSpec("आँख", "एक आँख झपकना", "Screenshot"),
    RaneGestureSpec("आँख", "दोनों आँखें बंद", "Device Lock"),
    RaneGestureSpec("होंठ", "दाएँ होंठ", "सामान्य हाँ"),
    RaneGestureSpec("होंठ", "बाएँ होंठ", "सामान्य नहीं"),
    RaneGestureSpec("होंठ", "Pout", "बहुत ज़्यादा पसंद"),
    RaneGestureSpec("होंठ", "होंठ काटना", "लगभग हाँ"),
    RaneGestureSpec("जीभ", "जीभ बाहर", "आश्चर्य / चौंकना"),
    RaneGestureSpec("जीभ", "जीभ बाहर + Undo अनुरोध", "Cancel / Undo शुरू; पहले पुष्टि पूछें")
)
@Composable
fun RaneGestureStudio(
    onBack: () -> Unit
) {
    var gestureLock by remember { mutableStateOf(true) }
    var sensitivity by remember { mutableFloatStateOf(0.65f) }
    var calibrationDone by remember { mutableStateOf(false) }
    var customGestureName by remember { mutableStateOf("") }
    var customGestureAction by remember { mutableStateOf("") }
    var selectedGroup by remember { mutableStateOf("सभी") }
    val groups = listOf("सभी", "हाथ", "सिर", "आँख", "होंठ", "जीभ")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("← वापस") }
            Spacer(Modifier.weight(1f))
            Text("GESTURE STUDIO", color = RaneCyan, fontWeight = FontWeight.Bold)
        }
        Text(
            "Gesture Controls",
            color = Color.White,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold
        )
        Text(
            "कुल 27 निर्धारित क्रियाएँ",
            color = RaneCyan,
            modifier = Modifier.padding(top = 4.dp, bottom = 12.dp)
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Gesture Lock", color = Color.White)
                Text("बंद रहने पर इशारों से कोई कमांड नहीं चलेगी।", color = Color.Gray, fontSize = 12.sp)
            }
            Switch(checked = gestureLock, onCheckedChange = { gestureLock = it })
        }
        Text("Sensitivity: ${(sensitivity * 100).toInt()}%", color = RaneCyan)
        Slider(value = sensitivity, onValueChange = { sensitivity = it }, valueRange = 0.1f..1f)
        OutlinedButton(
            onClick = { calibrationDone = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(if (calibrationDone) "Calibration अनुरोध दर्ज" else "Gesture Calibration")
        }
        Text(
            "नोट: यह सूची और नियंत्रण UI है। वास्तविक कैमरा पहचान के लिए MediaPipe Tasks, CameraX और मॉडल फ़ाइलें जोड़ना आवश्यक है; इस स्क्रीन से अभी कैमरा पहचान सक्रिय नहीं होती।",
            color = Color(0xFFFFC66D),
            fontSize = 12.sp,
            modifier = Modifier.padding(vertical = 10.dp)
        )
        Text("Custom Gesture", color = RaneCyan, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = customGestureName,
            onValueChange = { customGestureName = it },
            label = { Text("इशारे का नाम") },
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = customGestureAction,
            onValueChange = { customGestureAction = it },
            label = { Text("इसका काम") },
            modifier = Modifier.fillMaxWidth()
        )
        Text("आपका कस्टम इशारा इस स्क्रीन में अभी सहेजा नहीं जाता।", color = Color.Gray, fontSize = 11.sp)
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            groups.forEach { group ->
                FilterChip(
                    selected = selectedGroup == group,
                    onClick = { selectedGroup = group },
                    label = { Text(group) }
                )
            }
        }
        val shown = if (selectedGroup == "सभी") raneGestureSpecs
            else raneGestureSpecs.filter { it.group == selectedGroup }
        shown.forEach { spec ->
            Card(
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                colors = CardDefaults.cardColors(containerColor = RaneCard)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(spec.gesture, color = Color.White, fontSize = 22.sp, modifier = Modifier.width(82.dp))
                    Column(Modifier.weight(1f)) {
                        Text(spec.group, color = RaneCyan, fontSize = 11.sp)
                        Text(spec.action, color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        }
        Text(
            "सुरक्षा: जीभ बाहर निकालकर Cancel/Undo शुरू करने पर R@NE AI पहले पूछेगा: ‘क्या यह कमांड गलती से सक्रिय हुआ?’ पुष्टि मिलने के बाद ही Undo होगा।",
            color = Color.White,
            fontSize = 12.sp,
            modifier = Modifier.padding(top = 12.dp, bottom = 24.dp)
        )
    }
}
@Composable
fun RaneAttachmentPicker(
    onFileSelected: (Uri?) -> Unit,
    onStatusChange: (String) -> Unit
) {
    var showMenu by remember {
        mutableStateOf(false)
    }

    val photoLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent()
        ) { uri ->
            if (uri != null) {
                onFileSelected(uri)
                onStatusChange("Photo selected")
            }
        }

    val galleryLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent()
        ) { uri ->
            if (uri != null) {
                onFileSelected(uri)
                onStatusChange("Gallery image selected")
            }
        }

    val videoLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.GetContent()
        ) { uri ->
            if (uri != null) {
                onFileSelected(uri)
                onStatusChange("Video selected")
            }
        }

    val fileLauncher =
        rememberLauncherForActivityResult(
            contract = ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                onFileSelected(uri)
                onStatusChange("File selected")
            }
        }

    Box {
        IconButton(
            onClick = {
                showMenu = true
            }
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Attachments",
                tint = RaneCyan
            )
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = {
                showMenu = false
            }
        ) {
            DropdownMenuItem(
                text = {
                    Text("📷 Photo")
                },
                onClick = {
                    showMenu = false
                    photoLauncher.launch("image/*")
                }
            )

            DropdownMenuItem(
                text = {
                    Text("🖼️ Gallery")
                },
                onClick = {
                    showMenu = false
                    galleryLauncher.launch("image/*")
                }
            )

            DropdownMenuItem(
                text = {
                    Text("🎬 Video")
                },
                onClick = {
                    showMenu = false
                    videoLauncher.launch("video/*")
                }
            )

            DropdownMenuItem(
                text = {
                    Text("📎 File")
                },
                onClick = {
                    showMenu = false
                    fileLauncher.launch(
                        arrayOf("*/*")
                    )
                }
            )
        }
    }
}
suspend fun requestRaneAI(
    message: String,
    userId: String,
    conversationId: String
): String {
    return withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null

        try {
            val url = URL("$RANE_API/chat")

            connection =
                (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 20000
                    readTimeout = 60000
                    doOutput = true

                    setRequestProperty(
                        "Content-Type",
                        "application/json; charset=UTF-8"
                    )
                    setRequestProperty(
                        "Accept",
                        "application/json"
                    )
                }

            val requestData = JSONObject().apply {
                put("message", message)
                put("user_id", userId)
put("conversation_id", conversationId)
            }
 connection.outputStream.use { output ->
                output.write(
                    requestData.toString().toByteArray(
                        Charsets.UTF_8
                    )
                )
            }

            val responseCode = connection.responseCode

            val responseStream =
                if (responseCode in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }

            val responseText =
                responseStream?.bufferedReader()?.use {
                    it.readText()
                }.orEmpty()

            if (responseCode !in 200..299) {
                throw Exception(
                    "Server Error: $responseCode - $responseText"
                )
            }

            val responseJson =
                JSONObject(responseText)

            val reply = when {
                responseJson.has("reply") ->
                    responseJson.optString("reply")

                responseJson.has("response") ->
                    responseJson.optString("response")

                responseJson.has("message") ->
                    responseJson.optString("message")

                responseJson.has("content") ->
                    responseJson.optString("content")

                else -> ""
            }

            if (reply.isBlank()) {
                throw Exception(
                    "AI से खाली जवाब मिला।"
                )
            }

            reply

        } catch (error: Exception) {
            throw Exception(
                error.message ?: "AI connection failed"
            )
        } finally {
            connection?.disconnect()
        }
    }
}
fun cleanRaneSpeechText(text: String): String {
    return text
        .replace(Regex("[\\p{So}\\p{Cn}]"), " ")
        .replace(Regex("[*_#`~]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()
}

fun createRaneConversationTitle(
    message: String
): String {
    val cleanTitle = message
        .replace(Regex("\\s+"), " ")
        .trim()

    return if (cleanTitle.length > 35) {
        cleanTitle.take(35) + "..."
    } else {
        cleanTitle.ifBlank { "New Conversation" }
    }
}

fun createRaneUserId(): String {
    return "user_" + UUID.randomUUID().toString()
}

fun createRaneConversationId(): String {
    return "chat_" + UUID.randomUUID().toString()
}

fun formatRaneTimestamp(
    timestamp: Long
): String {
    return SimpleDateFormat(
        "dd MMM yyyy, hh:mm a",
        Locale.getDefault()
    ).format(Date(timestamp))
}

fun getRaneFileName(
    context: Context,
    uri: Uri
): String {
    var fileName = "Selected File"

    val cursor = context.contentResolver.query(
        uri,
        null,
        null,
        null,
        null
    )

    cursor?.use {
        if (it.moveToFirst()) {
            val nameIndex = it.getColumnIndex(
                OpenableColumns.DISPLAY_NAME
            )

            if (nameIndex >= 0) {
                fileName = it.getString(nameIndex)
                    ?: fileName
            }
        }
    }

    return fileName
}

