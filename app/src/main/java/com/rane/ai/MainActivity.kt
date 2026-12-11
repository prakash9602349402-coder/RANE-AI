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

@Composable
private fun ChatScreen(onBack: () -> Unit) {
    val messages = remember {
        mutableStateListOf(
            ChatMessage("नमस्कार! मैं R@NE AI हूँ। आपकी क्या सहायता कर सकता हूँ?", false)
        )
    }
    var inputText by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF10131C))
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack) {
                Text("← वापस", color = Color.White)
            }
            Text(
                "R@NE AI Chat",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages) { message ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = if (message.isUser)
                        Arrangement.End else Arrangement.Start
                ) {
                    Surface(
                        color = if (message.isUser) purple else Color(0xFF292D3A),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = message.text,
                            color = Color.White,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
            if (isLoading) {
                item {
                    Text("R@NE AI जवाब तैयार कर रहा है…", color = Color.LightGray)
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("अपना संदेश लिखें") },
                maxLines = 4
            )
            Spacer(modifier = Modifier.width(8.dp))
            Button(
                onClick = {
                    val question = inputText.trim()
                    if (question.isNotEmpty() && !isLoading) {
                        messages.add(ChatMessage(question, true))
                        inputText = ""
                        isLoading = true
                        requestRaneAI(messages.toList()) { answer ->
                            messages.add(ChatMessage(answer, false))
                            isLoading = false
                        }
                    }
                },
                enabled = inputText.isNotBlank() && !isLoading
            ) {
                Text("भेजें")
            }
        }
    }
}

@Composable
private fun VoiceAssistantScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var recognizedText by remember { mutableStateOf("") }
    var aiAnswer by remember { mutableStateOf("") }
 val voiceMessages = remember {
    mutableStateListOf(
        ChatMessage(
            "नमस्कार! मैं R@NE AI हूँ। आपकी पिछली बातचीत का संदर्भ बनाए रखूँगा।",
            false
        )
    )
 }
    var isListening by remember { mutableStateOf(false) }
    var isLoading by remember { mutableStateOf(false) }
    var ttsReady by remember { mutableStateOf(false) }
    var textToSpeech by remember { mutableStateOf<TextToSpeech?>(null) }
    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            textToSpeech?.stop()
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            speechRecognizer?.startListening(intent)
            isListening = true
        } else {
            aiAnswer = "आवाज़ सुनने की अनुमति नहीं मिली।"
        }
    }

    DisposableEffect(context) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                val languageResult = textToSpeech?.setLanguage(Locale("hi", "IN"))
                ttsReady = languageResult != TextToSpeech.LANG_MISSING_DATA &&
                    languageResult != TextToSpeech.LANG_NOT_SUPPORTED &&
                    languageResult != null
            }
        }
        textToSpeech = engine

        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            speechRecognizer = recognizer
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    isListening = true
                }

                override fun onBeginningOfSpeech() {
                    isListening = true
                }

                override fun onRmsChanged(rmsdB: Float) {}
                override fun onBufferReceived(buffer: ByteArray?) {}
                override fun onEndOfSpeech() {
                    isListening = false
                }

                override fun onError(error: Int) {
                    isListening = false
                    aiAnswer = "आवाज़ पहचानने में समस्या हुई। दोबारा प्रयास करें।"
                }

                override fun onResults(results: Bundle?) {
                    isListening = false
                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    recognizedText = spoken
                    if (spoken.isNotBlank()) {
                                         override fun onResults(results: Bundle?) {
                    isListening = false

                    val spoken = results
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()

                    recognizedText = spoken

                    if (spoken.isNotBlank()) {
                        isLoading = true
                        voiceMessages.add(ChatMessage(spoken, true))

                        requestRaneAI(voiceMessages.toList()) { answer ->
                            aiAnswer = answer
                            voiceMessages.add(ChatMessage(answer, false))
                            isLoading = false
                        }
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {}
                override fun onEvent(eventType: Int, params: Bundle?) {}
            })
        } else {
            aiAnswer = "इस फोन में Speech Recognition उपलब्ध नहीं है।"
        }

        onDispose {
            speechRecognizer?.destroy()
            speechRecognizer = null
            textToSpeech?.shutdown()
            textToSpeech = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF10131C))
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        TextButton(onClick = onBack) {
            Text("← वापस", color = Color.White)
        }
   
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            "Voice Assistant",
            color = Color.White,
            fontSize = 27.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text("अपनी आवाज़ से R@NE AI से बात करें", color = Color.LightGray, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(28.dp))
        Box(
            modifier = Modifier
                .size(150.dp)
                .background(purple, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                "R",
                color = Color.White,
                fontSize = 64.sp,
                fontWeight = FontWeight.Bold
            )
        }
        Spacer(modifier = Modifier.height(22.dp))
        Text(
            if (isListening) "सुन रहा हूँ..." else "बात करने के लिए बटन दबाएँ",
            color = Color.White,
            fontSize = 17.sp
        )
        if (recognizedText.isNotBlank()) {
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                "आपने कहा: $recognizedText",
                color = Color.LightGray,
                textAlign = TextAlign.Center
            )
        }
        if (isLoading) {
            Spacer(modifier = Modifier.height(16.dp))
            CircularProgressIndicator(color = Color.White)
        }
        if (aiAnswer.isNotBlank()) {
            Spacer(modifier = Modifier.height(18.dp))
            Text(aiAnswer, color = Color.White, textAlign = TextAlign.Center, fontSize = 16.sp)
            Spacer(modifier = Modifier.height(12.dp))
            Button(onClick = {
                if (ttsReady) {
                    textToSpeech?.speak(
                        aiAnswer,
                        TextToSpeech.QUEUE_FLUSH,
                        null,
                        "RANE_AI_ANSWER"
                    )
                } else {
                    aiAnswer = "हिंदी आवाज़ अभी तैयार नहीं है।"
                }
            }) {
                Text("जवाब सुनें")
            }
        }
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = {
                recognizedText = ""
                textToSpeech?.stop()
speechRecognizer?.cancel()
                aiAnswer = ""
                if (
                    ContextCompat.checkSelfPermission(
                        context,
                        Manifest.permission.RECORD_AUDIO
                    ) == PackageManager.PERMISSION_GRANTED
                ) {
                    val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE, "hi-IN")
                        putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "hi-IN")
                        putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
                    }
                    speechRecognizer?.startListening(intent)
                    isListening = true
                } else {
                    permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }
            },
            enabled = !isLoading
        ) {
            Text("🎙️ बोलना शुरू करें")
        }
        Spacer(modifier = Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                speechRecognizer?.stopListening()
                isListening = false
            },
            enabled = isListening,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("सुनना बंद करें")
        }
    }
}

