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
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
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
    var screen by remember { mutableStateOf("welcome") }
    var avatarName by remember { mutableStateOf("PICASSU") }
    var avatarType by remember { mutableStateOf("Robot") }
    var avatarColor by remember { mutableStateOf(Color(0xFF8B6CFF)) }
    var waveSettings by remember { mutableStateOf(WaveSettings()) }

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
                onAvatarStudio = { screen = "avatar" },
                onWaveStudio = { screen = "wave" }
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
@Composable
private fun WelcomeScreen(onStart: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "R@NE AI",
            color = Color.White,
            fontSize = 40.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "आपका AI सहायक",
            color = Color.LightGray,
            fontSize = 20.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "एक साझा दिमाग, Android और Web के लिए",
            color = Color.Gray,
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onStart,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("शुरू करें")
        }
    }
}

@Composable
private fun MainScreen(
    avatarName: String,
    avatarType: String,
    avatarColor: Color,
    waveSettings: WaveSettings,
    onAvatarStudio: () -> Unit,
    onWaveStudio: () -> Unit
) {
    val context = LocalContext.current

    val messages = remember {
        mutableStateListOf(
            ChatMessage(
                "नमस्कार! मैं $avatarName हूँ। आप मुझसे लिखकर या बोलकर बात कर सकते हैं।",
                false
            )
        )
    }

    var userInput by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var isListening by remember { mutableStateOf(false) }
    var isSpeaking by remember { mutableStateOf(false) }
    var recognizedText by remember { mutableStateOf("") }
    var ttsReady by remember { mutableStateOf(false) }
    var voiceLevel by remember { mutableFloatStateOf(0.15f) }

    var speechRecognizer by remember {
        mutableStateOf<SpeechRecognizer?>(null)
    }

    var textToSpeech by remember {
        mutableStateOf<TextToSpeech?>(null)
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            val intent = Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            ).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }

            try {
                speechRecognizer?.startListening(intent)
                isListening = true
            } catch (exception: Exception) {
                recognizedText = "आवाज़ शुरू नहीं हो सकी।"
                isListening = false
            }
        } else {
            recognizedText = "माइक्रोफोन की अनुमति आवश्यक है।"
        }
    }

    DisposableEffect(context) {
        var engine: TextToSpeech? = null

        engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val result = engine?.setLanguage(Locale("hi", "IN"))
                ttsReady =
                    result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }

        textToSpeech = engine

        val recognizer = if (
            SpeechRecognizer.isRecognitionAvailable(context)
        ) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }

        speechRecognizer = recognizer

        recognizer?.setRecognitionListener(
            object : RecognitionListener {

                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                }

                override fun onBeginningOfSpeech() {
                    voiceLevel = 0.5f
                }

                override fun onRmsChanged(rmsdB: Float) {
                    voiceLevel = ((rmsdB + 2f) / 12f)
                        .coerceIn(0.1f, 1f)
                }

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isListening = false
                    voiceLevel = 0.15f
                }

                override fun onError(error: Int) {
                    isListening = false
                    voiceLevel = 0.15f

                    recognizedText = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            "आवाज़ समझ नहीं आई। दोबारा बोलें।"

                        SpeechRecognizer.ERROR_NETWORK ->
                            "आवाज़ पहचानने में नेटवर्क की समस्या है।"

                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "माइक्रोफोन की अनुमति नहीं मिली।"

                        else ->
                            "आवाज़ पहचानने में समस्या हुई।"
                    }
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    voiceLevel = 0.15f

                    val spoken = results
                        ?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )
                        ?.firstOrNull()
                        .orEmpty()
                        .trim()

                    if (spoken.isNotBlank()) {
                        recognizedText = spoken

                        if (!isLoading) {
                            messages.add(ChatMessage(spoken, true))
                            isLoading = true

                            requestRaneAI(messages.toList()) { answer ->
                                messages.add(ChatMessage(answer, false))
                                isLoading = false
                            }
                        }
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}

                override fun onEvent(
                    eventType: Int,
                    params: Bundle?
                ) {}
            }
        )

        onDispose {
            recognizer?.cancel()
            recognizer?.destroy()
            engine?.stop()
            engine?.shutdown()
            speechRecognizer = null
            textToSpeech = null
        }
    }

    fun sendMessage() {
        val message = userInput.trim()

        if (message.isNotBlank() && !isLoading) {
            messages.add(ChatMessage(message, true))
            userInput = ""
            isLoading = true

            requestRaneAI(messages.toList()) { answer ->
                messages.add(ChatMessage(answer, false))
                isLoading = false
            }
        }
    }

    fun startListening() {
        if (isLoading || isSpeaking) return

        if (
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            val intent = Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            ).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            }

            try {
                speechRecognizer?.startListening(intent)
                isListening = true
            } catch (exception: Exception) {
                recognizedText = "माइक्रोफोन शुरू नहीं हो सका।"
            }
        } else {
            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }
    fun speakLastAnswer() {
        val answer = messages.lastOrNull { !it.isUser }?.text
            ?: return

        val engine = textToSpeech

        if (engine != null && ttsReady) {
            engine.setOnUtteranceProgressListener(
                object : android.speech.tts.UtteranceProgressListener() {

                    override fun onStart(utteranceId: String?) {
                        Handler(Looper.getMainLooper()).post {
                            isSpeaking = true
                        }
                    }

                    override fun onDone(utteranceId: String?) {
                        Handler(Looper.getMainLooper()).post {
                            isSpeaking = false
                        }
                    }

                    override fun onError(utteranceId: String?) {
                        Handler(Looper.getMainLooper()).post {
                            isSpeaking = false
                        }
                    }
                }
            )

            engine.speak(
                answer,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "RANE_AI_REPLY"
            )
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
                    fontWeight = FontWeight.Bold,
                    fontSize = 23.sp
                )
                Text(
                    text = "आपका AI साथी",
                    color = Color.LightGray,
                    fontSize = 12.sp
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(
                    onClick = onAvatarStudio,
                    contentPadding = PaddingValues(
                        horizontal = 10.dp,
                        vertical = 4.dp
                    )
                ) {
                    Text("👤 Avatar")
                }

                OutlinedButton(
                    onClick = onWaveStudio,
                    contentPadding = PaddingValues(
                        horizontal = 10.dp,
                        vertical = 4.dp
                    )
                ) {
                    Text("〰️ Waves")
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
            contentAlignment = Alignment.Center
        ) {
            HorizontalSoundWaves(
                settings = waveSettings.copy(
                    color = avatarColor,
                    automatic = waveSettings.automatic
                ),
                activityLevel = when {
                    isListening -> voiceLevel
                    isSpeaking -> 0.75f
                    isLoading -> 0.45f
                    else -> 0.15f
                }
            )

            AvatarFigure(
                name = avatarName,
                type = avatarType,
                color = avatarColor,
                speaking = isSpeaking
            )
        }

        Text(
            text = avatarName,
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )

        Text(
            text = if (isListening) {
                "आपकी बात सुन रहा हूँ..."
            } else if (isSpeaking) {
                "जवाब दे रहा हूँ..."
            } else {
                "आपसे बातचीत के लिए तैयार"
            },
            color = Color.LightGray,
            fontSize = 12.sp,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(messages) { message ->
                ChatBubble(message)
            }

            if (isLoading) {
                item {
                    Text(
                        text = "$avatarName जवाब तैयार कर रहा है...",
                        color = Color.LightGray,
                        fontSize = 13.sp
                    )
                }
            }
        }

        if (recognizedText.isNotBlank()) {
            Text(
                text = "पहचानी गई आवाज़: $recognizedText",
                color = Color.LightGray,
                fontSize = 12.sp
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = userInput,
                onValueChange = { userInput = it },
                modifier = Modifier.weight(1f),
                enabled = !isLoading,
                placeholder = {
                    Text("💭 यहाँ संदेश लिखें...")
                },
                maxLines = 3
            )

            Spacer(modifier = Modifier.width(6.dp))

            Button(
                onClick = { sendMessage() },
                enabled = userInput.isNotBlank() && !isLoading
            ) {
                Text("➤")
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = {
                    if (isListening) {
                        speechRecognizer?.stopListening()
                        isListening = false
                    } else {
                        startListening()
                    }
                },
                enabled = !isLoading && !isSpeaking,
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isListening) "सुनना बंद करें" else "🎙️ बोलें")
            }

            Button(
                onClick = {
                    if (isSpeaking) {
                        textToSpeech?.stop()
                        isSpeaking = false
                    } else {
                        speakLastAnswer()
                    }
                },
                enabled = ttsReady,
                modifier = Modifier.weight(1f)
            ) {
                Text(if (isSpeaking) "आवाज़ रोकें" else "🔊 सुनें")
            }
        }
    }
}
@Composable
private fun AvatarFigure(
    name: String,
    type: String,
    color: Color,
    speaking: Boolean
) {
    val infiniteTransition = rememberInfiniteTransition(
        label = "avatar_animation"
    )

    val floatOffset by infiniteTransition.animateFloat(
        initialValue = -3f,
        targetValue = 3f,
        animationSpec = infiniteRepeatable(
            animation = tween(1800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "avatar_float"
    )

    val mouthScale by animateFloatAsState(
        targetValue = if (speaking) 1f else 0.25f,
        animationSpec = tween(180),
        label = "mouth_animation"
    )

    Column(
        modifier = Modifier.offset(y = floatOffset.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(width = 150.dp, height = 175.dp)
                .background(
                    color.copy(alpha = 0.12f),
                    RoundedCornerShape(35.dp)
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(105.dp)
                        .background(color, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(22.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(13.dp)
                                    .background(Color.White, CircleShape)
                            )
                            Box(
                                modifier = Modifier
                                    .size(13.dp)
                                    .background(Color.White, CircleShape)
                            )
                        }

                        Spacer(modifier = Modifier.height(13.dp))

                        Box(
                            modifier = Modifier
                                .width(25.dp)
                                .height((4 + mouthScale * 9).dp)
                                .background(
                                    Color.White,
                                    RoundedCornerShape(50)
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(5.dp))

                Box(
                    modifier = Modifier
                        .width(85.dp)
                        .height(48.dp)
                        .background(
                            color.copy(alpha = 0.9f),
                            RoundedCornerShape(
                                topStart = 18.dp,
                                topEnd = 18.dp,
                                bottomStart = 8.dp,
                                bottomEnd = 8.dp
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = type.uppercase(),
                        color = Color.White,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@Composable
private fun HorizontalSoundWaves(
    settings: WaveSettings,
    activityLevel: Float
) {
    val infiniteTransition = rememberInfiniteTransition(
        label = "wave_animation"
    )

    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (Math.PI * 2).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (3000 / settings.speed.coerceAtLeast(0.2f))
                    .toInt()
                    .coerceAtLeast(500),
                easing = LinearEasing
            )
        ),
        label = "wave_phase"
    )

    Canvas(
        modifier = Modifier.fillMaxSize()
    ) {
        val centerY = size.height / 2f
        val amplitude = settings.height *
            if (settings.automatic) activityLevel else 0.7f

        val waveCount = settings.count.coerceIn(1, 10)

        for (wave in 0 until waveCount) {
            val offset = wave * 0.55f
            val path = Path()

            for (step in 0..100) {
                val x = size.width * step / 100f
                val progress = step / 100f

                val y = centerY +
                    sin(
                        progress * Math.PI * 5 +
                        phase +
                        offset
                    ).toFloat() * amplitude *
                    (0.45f + wave * 0.08f)

                if (step == 0) {
                    path.moveTo(x, y)
                } else {
                    path.lineTo(x, y)
                }
            }

            drawPath(
                path = path,
                color = settings.color.copy(
                    alpha = (settings.glow / (wave + 1))
                        .coerceIn(0.08f, 0.8f)
                ),
                style = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = settings.thickness
                )
            )
        }
    }
}
@Composable
private fun AvatarStudio(
    name: String,
    type: String,
    color: Color,
    onNameChange: (String) -> Unit,
    onTypeChange: (String) -> Unit,
    onColorChange: (Color) -> Unit,
    onBack: () -> Unit
) {
    val avatarTypes = listOf(
        "Robot",
        "Human",
        "Hybrid",
        "Cartoon"
    )

    val avatarColors = listOf(
        Color(0xFF8B6CFF),
        Color(0xFF2196F3),
        Color(0xFF00A88F),
        Color(0xFFE85D75),
        Color(0xFFFFA726),
        Color(0xFF9C27B0)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("← वापस")
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = "Avatar Studio",
                color = Color.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        AvatarFigure(
            name = name,
            type = type,
            color = color,
            speaking = false
        )

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Avatar का नाम",
            color = Color.White,
            fontWeight = FontWeight.Bold
        )

        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = {
                Text("नाम लिखें")
            }
        )

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Avatar का प्रकार",
            color = Color.White,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            avatarTypes.forEach { avatarType ->
                OutlinedButton(
                    onClick = {
                        onTypeChange(avatarType)
                    },
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(4.dp)
                ) {
                    Text(
                        text = avatarType,
                        fontSize = 10.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Avatar का रंग",
            color = Color.White,
            fontWeight = FontWeight.Bold
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            avatarColors.forEach { selectedColor ->
                Surface(
                    modifier = Modifier.size(38.dp),
                    shape = CircleShape,
                    color = selectedColor,
                    onClick = {
                        onColorChange(selectedColor)
                    },
                    border = if (color == selectedColor) {
                        androidx.compose.foundation.BorderStroke(
                            3.dp,
                            Color.White
                        )
                    } else {
                        null
                    }
                ) {}
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        Button(
            onClick = onBack,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("परिवर्तन लागू करें")
        }
    }
}
@Composable
private fun WaveStudio(
    settings: WaveSettings,
    onSettingsChange: (WaveSettings) -> Unit,
    onBack: () -> Unit
) {
    val waveColors = listOf(
        Color(0xFF8B6CFF),
        Color(0xFF2196F3),
        Color(0xFF00E5A8),
        Color(0xFFFF4081),
        Color(0xFFFFB300),
        Color(0xFFFFFFFF)
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onBack) {
                    Text("← वापस")
                }

                Text(
                    text = "Wave Studio",
                    color = Color.White,
                    fontSize = 23.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .background(
                        RaneCard,
                        RoundedCornerShape(18.dp)
                    )
            ) {
                HorizontalSoundWaves(
                    settings = settings,
                    activityLevel = 0.8f
                )
            }
        }

        item {
            Text(
                text = "Automatic Mode",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (settings.automatic) {
                        "आवाज़ के अनुसार Waves चलेंगी"
                    } else {
                        "Custom Mode सक्रिय है"
                    },
                    color = Color.LightGray
                )

                Switch(
                    checked = settings.automatic,
                    onCheckedChange = {
                        onSettingsChange(
                            settings.copy(automatic = it)
                        )
                    }
                )
            }
        }

        item {
            Text(
                text = "Waves का रंग",
                color = Color.White,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                waveColors.forEach { selectedColor ->
                    Surface(
                        modifier = Modifier.size(38.dp),
                        shape = CircleShape,
                        color = selectedColor,
                        onClick = {
                            onSettingsChange(
                                settings.copy(color = selectedColor)
                            )
                        },
                        border = if (settings.color == selectedColor) {
                            androidx.compose.foundation.BorderStroke(
                                3.dp,
                                Color.White
                            )
                        } else {
                            null
                        }
                    ) {}
                }
            }
        }

        item {
            Text(
                text = "गति: ${"%.1f".format(settings.speed)}",
                color = Color.White
            )

            Slider(
                value = settings.speed,
                onValueChange = {
                    onSettingsChange(settings.copy(speed = it))
                },
                valueRange = 0.5f..2f
            )
        }

        item {
            Text(
                text = "ऊँचाई: ${settings.height.toInt()}",
                color = Color.White
            )

            Slider(
                value = settings.height,
                onValueChange = {
                    onSettingsChange(settings.copy(height = it))
                },
                valueRange = 8f..50f
            )
        }

        item {
            Text(
                text = "Waves की संख्या: ${settings.count}",
                color = Color.White
            )

            Slider(
                value = settings.count.toFloat(),
                onValueChange = {
                    onSettingsChange(
                        settings.copy(count = it.toInt().coerceAtLeast(1))
                    )
                },
                valueRange = 2f..9f,
                steps = 6
            )
        }

        item {
            Text(
                text = "मोटाई: ${"%.1f".format(settings.thickness)}",
                color = Color.White
            )

            Slider(
                value = settings.thickness,
                onValueChange = {
                    onSettingsChange(settings.copy(thickness = it))
                },
                valueRange = 1f..6f
            )
        }

        item {
            Text(
                text = "चमक: ${"%.1f".format(settings.glow)}",
                color = Color.White
            )

            Slider(
                value = settings.glow,
                onValueChange = {
                    onSettingsChange(settings.copy(glow = it))
                },
                valueRange = 0.1f..1f
            )
        }

        item {
            OutlinedButton(
                onClick = {
                    onSettingsChange(WaveSettings())
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("डिफॉल्ट सेटिंग वापस लाएँ")
            }
        }

        item {
            Button(
                onClick = onBack,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("सेटिंग लागू करें")
            }
        }
    }
}
@Composable
private fun ChatBubble(message: ChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) {
            Arrangement.End
        } else {
            Arrangement.Start
        }
    ) {
        Surface(
            color = if (message.isUser) {
                RanePurple
            } else {
                RaneCard
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Text(
                text = message.text,
                color = Color.White,
                fontSize = 15.sp,
                modifier = Modifier.padding(
                    horizontal = 14.dp,
                    vertical = 10.dp
                )
            )
        }
    }
}
