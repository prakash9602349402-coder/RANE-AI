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
private fun requestRaneAI(
    userMessage: String,
    onResult: (String) -> Unit
) {
    thread {
        var answer = ""

        try {
            val connection =
                URL(RANE_API_URL).openConnection() as HttpURLConnection

            connection.requestMethod = "POST"
            connection.connectTimeout = 20000
            connection.readTimeout = 30000
            connection.doOutput = true
            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            val messageObject = JSONObject().apply {
                put("role", "user")
                put("content", userMessage)
            }

            val requestBody = JSONObject().apply {
                put("messages", JSONArray().put(messageObject))
            }

            connection.outputStream.use { output ->
                output.write(
                    requestBody.toString().toByteArray(Charsets.UTF_8)
                )
            }

            val responseCode = connection.responseCode

            val responseStream =
                if (responseCode in 200..299) {
                    connection.inputStream
                } else {
                    connection.errorStream
                }

            val responseText = responseStream
                ?.bufferedReader()
                ?.use { it.readText() }
                ?: ""

            if (responseCode in 200..299) {
                val json = JSONObject(responseText)
                answer = json.optString("reply", "").trim()

                if (answer.isBlank()) {
                    answer = "AI से खाली जवाब मिला। कृपया दोबारा प्रयास करें।"
                }
            } else {
                answer = "सर्वर में समस्या है। कृपया थोड़ी देर बाद प्रयास करें।"
            }

            connection.disconnect()

        } catch (e: Exception) {
            answer = "इंटरनेट कनेक्शन या AI सर्वर से जुड़ने में समस्या हुई।"
        }

        Handler(Looper.getMainLooper()).post {
            onResult(answer)
        }
    }
}

@Composable
private fun WelcomeScreen(
    onStart: () -> Unit
) {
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
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(12.dp))

        Text(
            text = "आपका AI सहायक",
            color = Color.LightGray,
            fontSize = 18.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "एक साझा दिमाग, Android और Web के लिए",
            color = Color.Gray,
            fontSize = 13.sp,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(32.dp))

        Button(
            onClick = onStart,
            colors = ButtonDefaults.buttonColors(
                containerColor = RanePurple
            ),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = "शुरू करें",
                fontSize = 17.sp
            )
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
        mutableStateListOf<ChatMessage>()
    }

    var inputText by remember {
        mutableStateOf("")
    }

    var statusText by remember {
        mutableStateOf("R@NE AI तैयार है")
    }

    var isListening by remember {
        mutableStateOf(false)
    }

    var isLoading by remember {
        mutableStateOf(false)
    }

    var ttsEngine by remember {
        mutableStateOf<TextToSpeech?>(null)
    }

    var speechRecognizer by remember {
        mutableStateOf<SpeechRecognizer?>(null)
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                statusText = "माइक्रोफोन की अनुमति मिल गई"
                isListening = true
            } else {
                statusText = "माइक्रोफोन की अनुमति आवश्यक है"
            }
        }

    DisposableEffect(context) {

        val engine = TextToSpeech(context) { result ->
            if (result == TextToSpeech.SUCCESS) {
                engineLanguage@ run {
                    ttsEngine?.language = Locale("hi", "IN")
                }
            }
        }

        ttsEngine = engine

        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {

                override fun onStart(utteranceId: String) {
                }

                override fun onDone(utteranceId: String) {
                }

                override fun onError(utteranceId: String) {
                }
            }
        )

        if (SpeechRecognizer.isRecognitionAvailable(context)) {

            val recognizer =
                SpeechRecognizer.createSpeechRecognizer(context)

            speechRecognizer = recognizer

            recognizer.setRecognitionListener(
                object : RecognitionListener {

                    override fun onReadyForSpeech(params: Bundle?) {
                        statusText = "सुन रहा हूँ..."
                    }

                    override fun onBeginningOfSpeech() {
                        statusText = "आपकी आवाज़ सुन रहा हूँ"
                    }

                    override fun onRmsChanged(rmsdB: Float) {
                    }

                    override fun onBufferReceived(buffer: ByteArray?) {
                    }

                    override fun onEndOfSpeech() {
                        isListening = false
                        statusText = "आपकी बात समझ रहा हूँ..."
                    }

                    override fun onError(error: Int) {
                        isListening = false
                        statusText = "आवाज़ पहचानने में समस्या हुई"
                    }

                    override fun onResults(results: Bundle?) {
                        isListening = false

                        val spokenText = results
                            ?.getStringArrayList(
                                SpeechRecognizer.RESULTS_RECOGNITION
                            )
                            ?.firstOrNull()
                            ?.trim()
                            .orEmpty()

                        if (spokenText.isNotBlank()) {
                            messages.add(
                                ChatMessage(spokenText, true)
                            )

                            isLoading = true
                            statusText = "AI जवाब तैयार कर रहा है..."

                            requestRaneAI(spokenText) { answer ->
                                messages.add(
                                    ChatMessage(answer, false)
                                )
                                isLoading = false
                                statusText = "R@NE AI तैयार है"
                            }
                        } else {
                            statusText = "आवाज़ समझ नहीं आई"
                        }
                    }

                    override fun onPartialResults(
                        partialResults: Bundle?
                    ) {
                    }

                    override fun onEvent(
                        eventType: Int,
                        params: Bundle?
                    ) {
                    }
                }
            )
        }

        onDispose {
            speechRecognizer?.destroy()
            speechRecognizer = null

            ttsEngine?.stop()
            ttsEngine?.shutdown()
            ttsEngine = null
        }
    }
    fun sendMessage() {
        val message = inputText.trim()

        if (message.isBlank() || isLoading) return

        messages.add(ChatMessage(message, true))
        inputText = ""
        isLoading = true
        statusText = "AI जवाब तैयार कर रहा है..."

        requestRaneAI(message) { answer ->
            messages.add(ChatMessage(answer, false))
            isLoading = false
            statusText = "R@NE AI तैयार है"
        }
    }

    fun startListening() {
        if (!SpeechRecognizer.isRecognitionAvailable(context)) {
            statusText = "इस डिवाइस पर आवाज़ पहचान उपलब्ध नहीं है"
            return
        }

        val permission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        )

        if (permission != PackageManager.PERMISSION_GRANTED) {
            permissionLauncher.launch(
                Manifest.permission.RECORD_AUDIO
            )
        } else {
            isListening = true
        }
    }

    fun speakLastAnswer() {
        val lastAnswer = messages
            .lastOrNull { !it.isUser }
            ?.text

        if (lastAnswer.isNullOrBlank()) {
            statusText = "अभी सुनने के लिए कोई जवाब नहीं है"
            return
        }

        val engine = ttsEngine

        if (engine == null) {
            statusText = "आवाज़ सेवा अभी तैयार नहीं है"
            return
        }

        engine.language = Locale("hi", "IN")
        engine.speak(
            lastAnswer,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "RANE_AI_REPLY"
        )
    }

    LaunchedEffect(isListening) {
        if (isListening) {
            val intent = Intent(
                RecognizerIntent.ACTION_RECOGNIZE_SPEECH
            ).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE,
                    "hi-IN"
                )
                putExtra(
                    RecognizerIntent.EXTRA_PARTIAL_RESULTS,
                    true
                )
            }

            try {
                speechRecognizer?.startListening(intent)
            } catch (e: Exception) {
                isListening = false
                statusText = "माइक्रोफोन शुरू नहीं हो सका"
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "R@NE AI",
                color = Color.White,
                fontSize = 23.sp,
                fontWeight = FontWeight.Bold
            )

            Text(
                text = avatarName,
                color = avatarColor,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = statusText,
            color = Color.LightGray,
            fontSize = 13.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp),
            contentAlignment = Alignment.Center
        ) {
            HorizontalSoundWaves(
                settings = waveSettings,
                active = isListening || isLoading
            )

            AvatarFigure(
                name = avatarName,
                type = avatarType,
                color = avatarColor
            )
        }

        Spacer(modifier = Modifier.height(8.dp))
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages) { message ->
                ChatBubble(message = message)
            }

            if (isLoading) {
                item {
                    Text(
                        text = "R@NE AI सोच रहा है...",
                        color = Color.LightGray,
                        fontSize = 13.sp
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it },
            modifier = Modifier.fillMaxWidth(),
            placeholder = {
                Text("अपना संदेश लिखें...")
            },
            enabled = !isLoading,
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = RanePurple,
                unfocusedBorderColor = Color.Gray,
                focusedPlaceholderColor = Color.Gray,
                unfocusedPlaceholderColor = Color.Gray,
                cursorColor = Color.White
            ),
            shape = RoundedCornerShape(16.dp),
            maxLines = 4
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Button(
                onClick = { sendMessage() },
                enabled = !isLoading && inputText.isNotBlank(),
                modifier = Modifier.weight(1f),
                colors = ButtonDefaults.buttonColors(
                    containerColor = RanePurple
                )
            ) {
                Text("भेजें")
            }

            OutlinedButton(
                onClick = {
                    if (isListening) {
                        speechRecognizer?.stopListening()
                        isListening = false
                        statusText = "सुनना बंद किया"
                    } else {
                        startListening()
                    }
                },
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    if (isListening) "रोकें" else "🎙️ बोलें"
                )
            }

            OutlinedButton(
                onClick = { speakLastAnswer() },
                modifier = Modifier.weight(1f)
            ) {
                Text("🔊 सुनें")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = onAvatarStudio,
                modifier = Modifier.weight(1f)
            ) {
                Text("अवतार")
            }

            OutlinedButton(
                onClick = onWaveStudio,
                modifier = Modifier.weight(1f)
            ) {
                Text("वेव सेटिंग")
            }
        }
    }
}
@Composable
private fun ChatBubble(
    message: ChatMessage
) {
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
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun AvatarFigure(
    name: String,
    type: String,
    color: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Box(
            modifier = Modifier
                .size(width = 116.dp, height = 126.dp),
            contentAlignment = Alignment.Center
        ) {

            Canvas(
                modifier = Modifier.fillMaxSize()
            ) {
                val centerX = size.width / 2f
                val headRadius = size.width * 0.27f

                drawCircle(
                    color = color.copy(alpha = 0.18f),
                    radius = headRadius * 1.35f,
                    center = androidx.compose.ui.geometry.Offset(
                        centerX,
                        size.height * 0.30f
                    )
                )

                drawCircle(
                    color = color,
                    radius = headRadius,
                    center = androidx.compose.ui.geometry.Offset(
                        centerX,
                        size.height * 0.30f
                    )
                )

                drawRoundRect(
                    color = color.copy(alpha = 0.85f),
                    topLeft = androidx.compose.ui.geometry.Offset(
                        size.width * 0.22f,
                        size.height * 0.57f
                    ),
                    size = androidx.compose.ui.geometry.Size(
                        size.width * 0.56f,
                        size.height * 0.38f
                    ),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                        24f,
                        24f
                    )
                )

                drawCircle(
                    color = Color.White,
                    radius = 4.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(
                        centerX - 12.dp.toPx(),
                        size.height * 0.30f
                    )
                )

                drawCircle(
                    color = Color.White,
                    radius = 4.dp.toPx(),
                    center = androidx.compose.ui.geometry.Offset(
                        centerX + 12.dp.toPx(),
                        size.height * 0.30f
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = name,
            color = Color.White,
            fontSize = 17.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = type,
            color = Color.LightGray,
            fontSize = 12.sp
        )
    }
}
@Composable
private fun HorizontalSoundWaves(
    settings: WaveSettings,
    active: Boolean
) {
    val transition = rememberInfiniteTransition()

    val animationProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 6.28318f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (3000 / settings.speed.coerceAtLeast(0.2f))
                    .toInt()
                    .coerceAtLeast(300),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        )
    )

    val activityFactor = if (active) 1.5f else 1f

    Canvas(
        modifier = Modifier.fillMaxSize()
    ) {
        val centerY = size.height / 2f
        val centerX = size.width / 2f
        val waveCount = settings.count.coerceIn(1, 12)

        for (index in 0 until waveCount) {

            val path = Path()
            val verticalOffset =
                (index - (waveCount - 1) / 2f) *
                    (settings.height * 0.35f)

            val amplitude =
                settings.height *
                    activityFactor *
                    (0.35f + index * 0.04f)

            val phase = animationProgress + index * 0.55f

            for (step in 0..100) {
                val x = size.width * step / 100f

                val relativeX =
                    (x - centerX) / centerX

                val envelope =
                    (1f - relativeX * relativeX)
                        .coerceAtLeast(0f)

                val y = centerY + verticalOffset +
                    sin(
                        (x / size.width * 4.5f * 3.14159f) +
                            phase
                    ) * amplitude * envelope

                if (step == 0) {
                    path.moveTo(x, y)
                } else {
                    path.lineTo(x, y)
                }
            }

            drawPath(
                path = path,
                color = settings.color.copy(
                    alpha = (settings.glow * 0.20f)
                        .coerceIn(0f, 1f)
                ),
                style = Stroke(
                    width = settings.thickness * 3f
                )
            )

            drawPath(
                path = path,
                color = settings.color,
                style = Stroke(
                    width = settings.thickness.coerceAtLeast(0.5f)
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
        "Human",
        "Robot",
        "Hybrid",
        "Cartoon"
    )

    val avatarColors = listOf(
        Color(0xFF8B6CFF),
        Color(0xFF00BCD4),
        Color(0xFF4CAF50),
        Color(0xFFFF9800),
        Color(0xFFE91E63),
        Color(0xFFFFFFFF)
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
                Text(
                    text = "← वापस",
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "Avatar Studio",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        AvatarFigure(
            name = name.ifBlank { "PICASSU" },
            type = type,
            color = color
        )

        Spacer(modifier = Modifier.height(28.dp))

        Text(
            text = "अवतार का नाम",
            color = Color.White,
            fontSize = 16.sp
        )

        Spacer(modifier = Modifier.height(8.dp))

        OutlinedTextField(
            value = name,
            onValueChange = onNameChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            placeholder = {
                Text("अवतार का नाम लिखें")
            },
            colors = OutlinedTextFieldDefaults.colors(
                focusedTextColor = Color.White,
                unfocusedTextColor = Color.White,
                focusedBorderColor = RanePurple,
                unfocusedBorderColor = Color.Gray
            )
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "अवतार का प्रकार",
            color = Color.White,
            fontSize = 16.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        avatarTypes.forEach { avatarType ->
            OutlinedButton(
                onClick = {
                    onTypeChange(avatarType)
                },
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.outlinedButtonColors(
                    containerColor = if (type == avatarType) {
                        RanePurple.copy(alpha = 0.35f)
                    } else {
                        Color.Transparent
                    },
                    contentColor = Color.White
                ),
                border = BorderStroke(
                    1.dp,
                    if (type == avatarType) {
                        RanePurple
                    } else {
                        Color.Gray
                    }
                )
            ) {
                Text(avatarType)
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "अवतार का रंग",
            color = Color.White,
            fontSize = 16.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            avatarColors.forEach { avatarColor ->
                Button(
                    onClick = {
                        onColorChange(avatarColor)
                    },
                    modifier = Modifier.size(42.dp),
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = avatarColor
                    ),
                    border = if (color == avatarColor) {
                        BorderStroke(3.dp, Color.White)
                    } else {
                        null
                    }
                ) {
                }
            }
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "चयन अपने आप मुख्य स्क्रीन पर लागू होगा।",
            color = Color.LightGray,
            fontSize = 12.sp,
            textAlign = TextAlign.Center
        )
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
        Color(0xFF00BCD4),
        Color(0xFF4CAF50),
        Color(0xFFFF9800),
        Color(0xFFE91E63),
        Color(0xFFFFFFFF)
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(20.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("← वापस", color = Color.White)
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = "Wave Studio",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(120.dp),
            contentAlignment = Alignment.Center
        ) {
            HorizontalSoundWaves(
                settings = settings,
                active = true
            )
        }

        Text(
            text = "वेव का रंग",
            color = Color.White,
            fontSize = 16.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            waveColors.forEach { waveColor ->
                Button(
                    onClick = {
                        onSettingsChange(
                            settings.copy(color = waveColor)
                        )
                    },
                    modifier = Modifier.size(40.dp),
                    contentPadding = PaddingValues(0.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = waveColor
                    ),
                    border = if (settings.color == waveColor) {
                        BorderStroke(3.dp, Color.White)
                    } else {
                        null
                    }
                ) {
                }
            }
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "गति: ${"%.1f".format(settings.speed)}",
            color = Color.White
        )

        Slider(
            value = settings.speed,
            onValueChange = {
                onSettingsChange(settings.copy(speed = it))
            },
            valueRange = 0.2f..3f
        )

        Text(
            text = "ऊँचाई: ${settings.height.toInt()}",
            color = Color.White
        )

        Slider(
            value = settings.height,
            onValueChange = {
                onSettingsChange(settings.copy(height = it))
            },
            valueRange = 8f..60f
        )

        Text(
            text = "वेव की संख्या: ${settings.count}",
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
            text = "मोटाई: ${"%.1f".format(settings.thickness)}",
            color = Color.White
        )

        Slider(
            value = settings.thickness,
            onValueChange = {
                onSettingsChange(settings.copy(thickness = it))
            },
            valueRange = 0.5f..6f
        )

        Text(
            text = "ग्लो: ${"%.1f".format(settings.glow)}",
            color = Color.White
        )

        Slider(
            value = settings.glow,
            onValueChange = {
                onSettingsChange(settings.copy(glow = it))
            },
            valueRange = 0f..1f
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "स्वचालित वेव",
                color = Color.White,
                modifier = Modifier.weight(1f)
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

        Spacer(modifier = Modifier.height(12.dp))

        OutlinedButton(
            onClick = {
                onSettingsChange(WaveSettings())
            },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("डिफॉल्ट सेटिंग")
        }

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "सेटिंग बदलते ही मुख्य स्क्रीन पर लागू होगी।",
            color = Color.LightGray,
            fontSize = 12.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
