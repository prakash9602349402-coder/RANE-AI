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

@Composable
fun MainScreen(
    messages: SnapshotStateList<ChatMessage>,
    messageInput: String,
    onMessageChange: (String) -> Unit,
    isListening: Boolean,
    isSpeaking: Boolean,
    isLoading: Boolean,
    voiceStatus: String,
    avatar: AvatarProfile,
    waveSettings: WaveSettings,
    onSend: () -> Unit,
    onVoice: () -> Unit,
    onAvatar: () -> Unit,
    onWaves: () -> Unit,
    onStopSpeaking: () -> Unit
) {
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.lastIndex)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "R@NE AI",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = voiceStatus,
                    color = RaneCyan,
                    fontSize = 12.sp
                )
            }

            Row {
                IconButton(onClick = onAvatar) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Avatar Studio",
                        tint = Color.White
                    )
                }
                IconButton(onClick = onWaves) {
                    Icon(
                        Icons.Default.MoreVert,
                        contentDescription = "Wave Studio",
                        tint = RaneCyan
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(230.dp),
            contentAlignment = Alignment.Center
        ) {
            HorizontalSoundWaves(
                settings = waveSettings,
                active = isListening || isSpeaking || isLoading
            )

            AvatarFigure(
                name = avatar.name,
                type = avatar.type
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            state = listState,
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 12.dp)
        ) {
            items(
                items = messages,
                key = { it.id }
            ) { message ->
                ChatBubble(message = message)
            }

            if (isLoading) {
                item {
                    Text(
                        text = "PICASSU जवाब तैयार कर रहा है...",
                        color = RaneCyan,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(RaneCard)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                // Attachment menu अगली UI integration में जोड़ा जाएगा।
            }) {
                Icon(
                    Icons.Default.Add,
                    contentDescription = "Attachment",
                    tint = RaneCyan
                )
            }

            BasicTextField(
                value = messageInput,
                onValueChange = onMessageChange,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp),
                textStyle = androidx.compose.ui.text.TextStyle(
                    color = Color.White,
                    fontSize = 15.sp
                ),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(
                    RaneCyan
                ),
                decorationBox = { innerTextField ->
                    Box {
                        if (messageInput.isEmpty()) {
                            Text(
                                "अपना संदेश लिखें...",
                                color = Color.Gray,
                                fontSize = 14.sp
                            )
                        }
                        innerTextField()
                    }
                }
            )

            IconButton(
                onClick = {
                    if (isSpeaking) onStopSpeaking()
                    else onVoice()
                }
            ) {
                Icon(
                    Icons.Default.Mic,
                    contentDescription = "Voice",
                    tint = if (isListening || isSpeaking) {
                        RaneCyan
                    } else {
                        Color.White
                    }
                )
            }

            IconButton(
                onClick = onSend,
                enabled = messageInput.isNotBlank() && !isLoading
            ) {
                Icon(
                    Icons.Default.Send,
                    contentDescription = "Send",
                    tint = RaneCyan
                )
            }
        }
    }
}

@Composable
fun ChatBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) {
            Arrangement.End
        } else {
            Arrangement.Start
        }
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 300.dp)
                .clip(
                    RoundedCornerShape(
                        topStart = 18.dp,
                        topEnd = 18.dp,
                        bottomStart = if (message.isUser) 18.dp else 4.dp,
                        bottomEnd = if (message.isUser) 4.dp else 18.dp
                    )
                )
                .background(
                    if (message.isUser) RanePurple else RaneCard
                )
                .padding(13.dp)
        ) {
            Text(
                text = message.text,
                color = Color.White,
                fontSize = 15.sp,
                lineHeight = 22.sp
            )
        }
    }
}

@Composable
fun AvatarFigure(
    name: String,
    type: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Canvas(
            modifier = Modifier.size(
                width = 150.dp,
                height = 175.dp
            )
        ) {
            val centerX = size.width / 2f

            val headWidth = size.width * 0.62f
            val headHeight = size.height * 0.43f

            val headTop = size.height * 0.06f

            drawRoundRect(
                color = Color(0xFF424C60),
                topLeft = Offset(
                    centerX - headWidth / 2,
                    headTop
                ),
                size = androidx.compose.ui.geometry.Size(
                    headWidth,
                    headHeight
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    24.dp.toPx()
                )
            )

            drawRoundRect(
                color = Color(0xFF182435),
                topLeft = Offset(
                    centerX - headWidth * 0.40f,
                    headTop + headHeight * 0.18f
                ),
                size = androidx.compose.ui.geometry.Size(
                    headWidth * 0.80f,
                    headHeight * 0.56f
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    12.dp.toPx()
                )
            )

            val eyeY = headTop + headHeight * 0.43f
            val eyeOffset = headWidth * 0.20f

            drawCircle(
                color = RaneCyan,
                radius = 5.dp.toPx(),
                center = Offset(centerX - eyeOffset, eyeY)
            )

            drawCircle(
                color = RaneCyan,
                radius = 5.dp.toPx(),
                center = Offset(centerX + eyeOffset, eyeY)
            )

            drawLine(
                color = RaneCyan,
                start = Offset(
                    centerX - 12.dp.toPx(),
                    headTop + headHeight * 0.65f
                ),
                end = Offset(
                    centerX + 12.dp.toPx(),
                    headTop + headHeight * 0.65f
                ),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )

            drawRoundRect(
                color = Color(0xFF59677D),
                topLeft = Offset(
                    centerX - size.width * 0.39f,
                    size.height * 0.55f
                ),
                size = androidx.compose.ui.geometry.Size(
                    size.width * 0.78f,
                    size.height * 0.39f
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    25.dp.toPx()
                )
            )

            drawCircle(
                color = RanePurple,
                radius = 9.dp.toPx(),
                center = Offset(
                    centerX,
                    size.height * 0.68f
                )
            )
        }

        Spacer(modifier = Modifier.height(5.dp))

        Text(
            text = name,
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = type,
            color = RaneCyan,
            fontSize = 12.sp
        )
    }
}

@Composable
fun HorizontalSoundWaves(
    settings: WaveSettings,
    active: Boolean
) {
    val infiniteTransition = rememberInfiniteTransition(
        label = "RaneWaveAnimation"
    )

    val animationProgress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (1800 / settings.speed.coerceIn(0.25f, 3f))
                    .toInt()
                    .coerceAtLeast(300),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "WaveProgress"
    )

    val movement = if (settings.automatic) {
        if (active) 1.5f else 0.55f
    } else {
        0f
    }

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(settings.height.dp + 40.dp)
    ) {
        val centerY = size.height / 2f
        val amplitude = settings.height.coerceIn(10f, 120f) *
            movement * density

        val waveCount = settings.count.coerceIn(1, 12)

        for (waveIndex in 0 until waveCount) {
            val path = Path()
            val phase = animationProgress +
                waveIndex * 0.45f

            val offsetFactor = waveIndex -
                (waveCount - 1) / 2f

            val verticalOffset = offsetFactor * 5.dp.toPx()

            for (step in 0..120) {
                val x = size.width * step / 120f

                val normalizedX =
                    (step / 120f) * 2f * Math.PI

                val envelope = kotlin.math.sin(
                    normalizedX / 2.0
                ).toFloat().let {
                    kotlin.math.abs(it)
                }

                val waveY = kotlin.math.sin(
                    normalizedX * 2.0 + phase
                ).toFloat()

                val y = centerY +
                    verticalOffset +
                    waveY * envelope * amplitude

                if (step == 0) {
                    path.moveTo(x, y)
                } else {
                    path.lineTo(x, y)
                }
            }

            if (settings.glow && movement > 0f) {
                drawPath(
                    path = path,
                    color = settings.color.copy(alpha = 0.16f),
                    style = Stroke(
                        width = settings.thickness.dp.toPx() * 4f,
                        cap = StrokeCap.Round
                    )
                )
            }

            drawPath(
                path = path,
                color = settings.color.copy(
                    alpha = if (active) 0.95f else 0.55f
                ),
                style = Stroke(
                    width = settings.thickness.coerceIn(1f, 8f)
                        .dp.toPx(),
                    cap = StrokeCap.Round
                )
            )
        }
    }
}

@Composable
fun AvatarStudio(
    avatar: AvatarProfile,
    onAvatarChange: (AvatarProfile) -> Unit,
    onBack: () -> Unit
) {
    val avatarTypes = listOf(
        "Human",
        "Robot",
        "Hybrid",
        "Cartoon"
    )

    val genders = listOf("Male", "Female")

    val ageGroups = listOf(
        "Child",
        "Young Adult",
        "Elderly"
    )

    val personalities = listOf(
        "Serious",
        "Friendly",
        "Calm",
        "Funny",
        "Professional"
    )

    val languages = listOf(
        "Hindi",
        "English",
        "Marwari",
        "Rajasthani",
        "Sanskrit",
        "Bengali",
        "Tamil",
        "Telugu",
        "Marathi",
        "Gujarati",
        "Punjabi",
        "Other Indian Languages"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("← वापस", color = RaneCyan)
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                "AVATAR STUDIO",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 19.sp
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            contentAlignment = Alignment.Center
        ) {
            AvatarFigure(
                name = avatar.name,
                type = avatar.type
            )
        }

        Text(
            "Avatar का नाम",
            color = Color.White,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(6.dp))

        OutlinedTextField(
            value = avatar.name,
            onValueChange = {
                onAvatarChange(avatar.copy(name = it))
            },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("नाम लिखें") }
        )

        Spacer(modifier = Modifier.height(14.dp))

        Text("Avatar का प्रकार", color = RaneCyan)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            avatarTypes.forEach { type ->
                FilterChip(
                    selected = avatar.type == type,
                    onClick = {
                        onAvatarChange(avatar.copy(type = type))
                    },
                    label = { Text(type) }
                )
            }
        }

        Text("लिंग", color = RaneCyan)

        Row {
            genders.forEach { gender ->
                FilterChip(
                    selected = avatar.gender == gender,
                    onClick = {
                        onAvatarChange(
                            avatar.copy(gender = gender)
                        )
                    },
                    label = { Text(gender) }
                )
            }
        }

        Text("आयु-वर्ग", color = RaneCyan)

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            ageGroups.forEach { age ->
                FilterChip(
                    selected = avatar.ageGroup == age,
                    onClick = {
                        onAvatarChange(
                            avatar.copy(ageGroup = age)
                        )
                    },
                    label = { Text(age) }
                )
            }
        }

        Text("व्यक्तित्व", color = RaneCyan)

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            personalities.take(3).forEach { personality ->
                FilterChip(
                    selected = avatar.personality == personality,
                    onClick = {
                        onAvatarChange(
                            avatar.copy(personality = personality)
                        )
                    },
                    label = { Text(personality) }
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            personalities.drop(3).forEach { personality ->
                FilterChip(
                    selected = avatar.personality == personality,
                    onClick = {
                        onAvatarChange(
                            avatar.copy(personality = personality)
                        )
                    },
                    label = { Text(personality) }
                )
            }
        }

        Text("आवाज़ की भाषा", color = RaneCyan)

        var languageExpanded by remember {
            mutableStateOf(false)
        }

        Box {
            OutlinedButton(
                onClick = { languageExpanded = true },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(avatar.language)
            }

            DropdownMenu(
                expanded = languageExpanded,
                onDismissRequest = {
                    languageExpanded = false
                }
            ) {
                languages.forEach { language ->
                    DropdownMenuItem(
                        text = { Text(language) },
                        onClick = {
                            onAvatarChange(
                                avatar.copy(language = language)
                            )
                            languageExpanded = false
                        }
                    )
                }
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
    val waveColors = listOf(
        Color(0xFF35D6E8),
        Color(0xFF6745AC),
        Color(0xFF00E676),
        Color(0xFFFFC107),
        Color(0xFFFF4081),
        Color(0xFFFFFFFF),
        Color(0xFFFF5722),
        Color(0xFF448AFF)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("← वापस", color = RaneCyan)
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                "SOUND WAVES STUDIO",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 17.sp
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(160.dp),
            contentAlignment = Alignment.Center
        ) {
            HorizontalSoundWaves(
                settings = settings,
                active = true
            )
        }

        Text(
            "तरंगों का रंग",
            color = Color.White,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            waveColors.forEach { color ->
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(color)
                        .clickable {
                            onSettingsChange(
                                settings.copy(color = color)
                            )
                        }
                ) {
                    if (settings.color == color) {
                        Text(
                            "✓",
                            color = Color.Black,
                            modifier = Modifier.align(Alignment.Center)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            "तरंगों की गति: ${"%.1f".format(settings.speed)}",
            color = Color.White
        )

        Slider(
            value = settings.speed,
            onValueChange = {
                onSettingsChange(settings.copy(speed = it))
            },
            valueRange = 0.25f..3f
        )

        Text(
            "तरंगों की ऊँचाई: ${settings.height.toInt()}",
            color = Color.White
        )

        Slider(
            value = settings.height,
            onValueChange = {
                onSettingsChange(settings.copy(height = it))
            },
            valueRange = 10f..120f
        )

        Text(
            "तरंगों की संख्या: ${settings.count}",
            color = Color.White
        )

        Slider(
            value = settings.count.toFloat(),
            onValueChange = {
                onSettingsChange(
                    settings.copy(count = it.toInt())
                )
            },
            valueRange = 1f..12f,
            steps = 10
        )

        Text(
            "तरंगों की मोटाई: ${"%.1f".format(settings.thickness)}",
            color = Color.White
        )

        Slider(
            value = settings.thickness,
            onValueChange = {
                onSettingsChange(
                    settings.copy(thickness = it)
                )
            },
            valueRange = 1f..8f
        )
    }
}

        Spacer(modifier = Modifier.height(12.dp))

        HorizontalDivider(
            color = Color.DarkGray
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    "Glow Effect",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "तरंगों के चारों ओर चमक",
                    color = Color.Gray,
                    fontSize = 12.sp
                )
            }

            Switch(
                checked = settings.glow,
                onCheckedChange = {
                    onSettingsChange(
                        settings.copy(glow = it)
                    )
                }
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    "Automatic Animation",
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    "तरंगों की गति अपने आप चलाएँ",
                    color = Color.Gray,
                    fontSize = 12.sp
                )
            }

            Switch(
                checked = settings.automatic,
                onCheckedChange = {
                    onSettingsChange(
                        settings.copy(automatic = it)
                    )
                }
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        OutlinedButton(
            onClick = {
                onSettingsChange(WaveSettings())
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                "मूल सेटिंग्स वापस करें",
                color = RaneCyan
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = if (settings.automatic) {
                "Automatic Mode चालू है। तरंगें एनिमेट होंगी।"
            } else {
                "Automatic Mode बंद है। तरंगें स्थिर रहेंगी।"
            },
            color = Color.LightGray,
            fontSize = 12.sp
        )
    }
}

