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
            fontSize = 38.sp,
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
private fun HomeScreen(
    onChat: () -> Unit,
    onVoice: () -> Unit,
    onSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "R@NE AI",
            color = Color.White,
            fontSize = 32.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "आपका स्वागत है",
            color = Color.LightGray,
            fontSize = 18.sp
        )

        Spacer(modifier = Modifier.height(30.dp))

        Button(
            onClick = onChat,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("AI Chat")
        }

        Spacer(modifier = Modifier.height(14.dp))

        Button(
            onClick = onVoice,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Voice Assistant")
        }

        Spacer(modifier = Modifier.height(14.dp))

        OutlinedButton(
            onClick = onSettings,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("Settings")
        }

        Spacer(modifier = Modifier.height(35.dp))

        Text(
            text = "R@NE AI • Version 3.0",
            color = Color.Gray,
            fontSize = 12.sp
        )
    }
}

@Composable
private fun ChatScreen(onBack: () -> Unit) {
    val context = LocalContext.current

    val messages = remember {
        mutableStateListOf(
            ChatMessage(
                "नमस्कार! मैं R@NE AI हूँ। आप लिखकर या बोलकर सवाल पूछ सकते हैं।",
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
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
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
                recognizedText = "आवाज़ शुरू नहीं हो सकी। दोबारा प्रयास करें।"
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

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {}

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isListening = false
                }

                override fun onError(error: Int) {
                    isListening = false
                    recognizedText = when (error) {
                        SpeechRecognizer.ERROR_NO_MATCH ->
                            "आवाज़ समझ नहीं आई। दोबारा बोलें।"

                        SpeechRecognizer.ERROR_NETWORK ->
                            "आवाज़ पहचानने में नेटवर्क की समस्या है।"

                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "माइक्रोफोन की अनुमति नहीं मिली।"

                        else ->
                            "आवाज़ पहचानने में समस्या हुई। दोबारा प्रयास करें।"
                    }
                }

                override fun onResults(results: Bundle?) {
                    isListening = false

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

                override fun onPartialResults(
                    partialResults: Bundle?
                ) {}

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
        if (isLoading) return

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
                text = "R@NE AI Chat",
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 20.sp
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages) { message ->
                ChatBubble(message)
            }

            if (isLoading) {
                item {
                    Text(
                        text = "R@NE AI जवाब तैयार कर रहा है...",
                        color = Color.LightGray,
                        fontSize = 14.sp
                    )
                }
            }
        }

        if (recognizedText.isNotBlank()) {
            Text(
                text = "पहचानी गई आवाज़: $recognizedText",
                color = Color.LightGray,
                fontSize = 13.sp
            )

            Spacer(modifier = Modifier.height(8.dp))
        }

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
                    Text("अपना संदेश लिखें")
                },
                maxLines = 4
            )

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = { sendMessage() },
                enabled = userInput.isNotBlank() && !isLoading
            ) {
                Text("भेजें")
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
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
                enabled = !isLoading,
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    if (isListening) "सुनना बंद करें"
                    else "🎙️ बोलें"
                )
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
                Text(
                    if (isSpeaking) "आवाज़ रोकें"
                    else "🔊 जवाब सुनें"
                )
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
                modifier = Modifier.padding(14.dp)
            )
        }
    }
}

@Composable
private fun SettingsScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(20.dp)
    ) {
        TextButton(onClick = onBack) {
            Text("← वापस")
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Settings",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "R@NE AI",
            color = Color.White,
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Version 3.0",
            color = Color.LightGray,
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "AI इंजन: Cloudflare Worker + OpenRouter",
            color = Color.LightGray,
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Android और Web के लिए साझा AI कनेक्शन",
            color = Color.LightGray,
            fontSize = 14.sp
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "आवाज़: हिंदी (hi-IN)",
            color = Color.LightGray,
            fontSize = 14.sp
        )
    }
}
