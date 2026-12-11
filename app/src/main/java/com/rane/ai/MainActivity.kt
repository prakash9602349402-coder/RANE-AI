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
    WELCOME,
    HOME,
    CHAT,
    VOICE,
    SETTINGS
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

                RaneScreen.WELCOME -> {
                    WelcomeScreen {
                        screen = RaneScreen.HOME
                    }
                }

                RaneScreen.HOME -> {
                    DashboardScreen(
                        onChat = {
                            screen = RaneScreen.CHAT
                        },
                        onVoice = {
                            screen = RaneScreen.VOICE
                        },
                        onSettings = {
                            screen = RaneScreen.SETTINGS
                        }
                    )
                }

                RaneScreen.CHAT -> {
                    ChatScreen {
                        screen = RaneScreen.HOME
                    }
                }

                RaneScreen.VOICE -> {
                    VoiceAssistantScreen {
                        screen = RaneScreen.HOME
                    }
                }

                RaneScreen.SETTINGS -> {
                    FeatureScreen(
                        title = "Settings",
                        message = "यहाँ R@NE AI की सेटिंग और नियंत्रण मिलेंगे।"
                    ) {
                        screen = RaneScreen.HOME
                    }
                }
            }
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
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {

        Text(
            text = "R@NE AI",
            fontSize = 38.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "आपका AI सहायक तैयार हो रहा है",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(modifier = Modifier.height(48.dp))

        Button(
            onClick = onStart,
            shape = RoundedCornerShape(50.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = purple
            )
        ) {
            Text(
                text = "शुरू करें",
                fontSize = 18.sp
            )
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
        modifier = Modifier
            .fillMaxSize()
            .padding(22.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {

        Spacer(modifier = Modifier.height(24.dp))

        Text(
            text = "R@NE AI",
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            color = purple
        )

        Text(
            text = "आपका व्यक्तिगत AI सहायक",
            fontSize = 17.sp
        )

        Spacer(modifier = Modifier.height(12.dp))

        DashboardCard(
            symbol = "💬",
            title = "AI Chat",
            description = "AI से बातचीत करें",
            onClick = onChat
        )

        DashboardCard(
            symbol = "🎙️",
            title = "Voice Assistant",
            description = "आवाज़ से सहायक चलाएँ",
            onClick = onVoice
        )

        DashboardCard(
            symbol = "⚙️",
            title = "Settings",
            description = "सहायक की सेटिंग",
            onClick = onSettings
        )

        Spacer(modifier = Modifier.weight(1f))

        Text(
            text = "R@NE AI • Version 1.0",
            modifier = Modifier.align(Alignment.CenterHorizontally),
            color = Color.Gray,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun DashboardCard(
    symbol: String,
    title: String,
    description: String,
    onClick: () -> Unit
) {

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable {
                onClick()
            },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(3.dp)
    ) {

        Row(
            modifier = Modifier.padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                text = symbol,
                fontSize = 32.sp
            )

            Spacer(modifier = Modifier.width(18.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {

                Text(
                    text = title,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = description,
                    fontSize = 14.sp,
                    color = Color.Gray
                )
            }

            Text(
                text = "›",
                fontSize = 30.sp,
                color = purple
            )
        }
    }
}

@Composable
private fun ChatScreen(
    onBack: () -> Unit
) {

    val messages = remember {
        mutableStateListOf(
            ChatMessage(
                "नमस्कार! मैं R@NE AI हूँ। आपकी क्या सहायता कर सकता हूँ?",
                false
            )
        )
    }

    var inputText by remember {
        mutableStateOf("")
    }

    var isLoading by remember {
        mutableStateOf(false)
    }

    Column(
        modifier = Modifier.fillMaxSize()
    ) {

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(purple)
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            Text(
                text = "‹",
                color = Color.White,
                fontSize = 32.sp,
                modifier = Modifier.clickable {
                    onBack()
                }
            )

            Spacer(modifier = Modifier.width(16.dp))

            Column {

                Text(
                    text = "R@NE AI Chat",
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    text = "आपका AI सहायक",
                    color = Color.White
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {

            items(messages) { message ->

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
                            purple
                        } else {
                            Color(0xFF252A35)
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.widthIn(max = 300.dp)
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
                    CircularProgressIndicator(
                        color = purple,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            OutlinedTextField(
                value = inputText,
                onValueChange = {
                    inputText = it
                },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text("अपना संदेश लिखें...")
                },
                maxLines = 4
            )

            Spacer(modifier = Modifier.width(8.dp))

            Button(
                onClick = {
                    val text = inputText.trim()

                    if (text.isNotEmpty() && !isLoading) {
                        inputText = ""

                        sendChatMessage(
                            text = text,
                            messages = messages,
                            onLoading = {
                                isLoading = it
                            }
                        )
                    }
                },
                enabled = !isLoading
            ) {
                Text("भेजें")
            }
        }
    }
}

private fun sendChatMessage(
    text: String,
    messages: MutableList<ChatMessage>,
    onLoading: (Boolean) -> Unit
) {

    messages.add(
        ChatMessage(text, true)
    )

    onLoading(true)

    requestRaneAI(messages) { answer ->

        messages.add(
            ChatMessage(answer, false)
        )

        onLoading(false)
    }
}

private fun requestRaneAI(
    history: List<ChatMessage>,
    onResult: (String) -> Unit
) {

    val workerUrl =
        "https://rane-ai.prakash9602349402.workers.dev/api/chat"

    val jsonMessages = JSONArray()

    val systemMessage = JSONObject().apply {
        put("role", "system")
        put(
            "content",
            "आप R@NE AI हैं। हमेशा विनम्रता से हिंदी में उत्तर दें। " +
                "उपयोगकर्ता को आप कहकर संबोधित करें। " +
                "स्पष्ट और उपयोगी उत्तर दें।"
        )
    }

    jsonMessages.put(systemMessage)

    history.takeLast(18).forEach { message ->

        val item = JSONObject().apply {
            put(
                "role",
                if (message.isUser) "user" else "assistant"
            )
            put("content", message.text)
        }

        jsonMessages.put(item)
    }

    val requestBody = JSONObject().apply {
        put("messages", jsonMessages)
    }

    Thread {

        var answer: String

        var connection: HttpURLConnection? = null

        try {

            connection = URL(workerUrl).openConnection()
                as HttpURLConnection

            connection.requestMethod = "POST"
            connection.connectTimeout = 20000
            connection.readTimeout = 30000
            connection.doOutput = true

            connection.setRequestProperty(
                "Content-Type",
                "application/json; charset=UTF-8"
            )

            connection.outputStream.use { output ->
                output.write(
                    requestBody.toString().toByteArray(Charsets.UTF_8)
                )
            }

            val responseCode = connection.responseCode

            val responseText = if (responseCode in 200..299) {
                connection.inputStream.bufferedReader().use {
                    it.readText()
                }
            } else {
                connection.errorStream?.bufferedReader()?.use {
                    it.readText()
                } ?: "सर्वर से जवाब नहीं मिला।"
            }

            val responseJson = JSONObject(responseText)

            answer = if (
                responseCode in 200..299 &&
                responseJson.optBoolean("success")
            ) {
                responseJson.optString(
                    "reply",
                    "मुझे कोई जवाब नहीं मिला।"
                ).ifBlank {
                    "AI से खाली जवाब मिला।"
                }
            } else {
                responseJson.optString(
                    "error",
                    "AI सर्वर में समस्या आई।"
                )
            }

        } catch (e: Exception) {

            answer = "कनेक्शन में समस्या है: ${e.message}"

        } finally {

            connection?.disconnect()
        }

        Handler(Looper.getMainLooper()).post {
            onResult(answer)
        }

    }.start()
}

@Composable
private fun VoiceAssistantScreen(
    onBack: () -> Unit
) {

    val context = LocalContext.current

    var recognizedText by remember {
        mutableStateOf("")
    }

    var aiAnswer by remember {
        mutableStateOf("")
    }

    var isListening by remember {
        mutableStateOf(false)
    }

    var isLoading by remember {
        mutableStateOf(false)
    }

    var ttsReady by remember {
        mutableStateOf(false)
    }

    val conversation = remember {
        mutableStateListOf<ChatMessage>()
    }

    var speechRecognizer by remember {
        mutableStateOf<SpeechRecognizer?>(null)
    }

    var textToSpeech by remember {
        mutableStateOf<TextToSpeech?>(null)
    }

    DisposableEffect(context) {

        val engine = TextToSpeech(context) { status ->

            if (status == TextToSpeech.SUCCESS) {

                val result = engine.setLanguage(
                    Locale("hi", "IN")
                )

                ttsReady =
                    result != TextToSpeech.LANG_MISSING_DATA &&
                    result != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }

        textToSpeech = engine

        onDispose {
            engine.stop()
            engine.shutdown()
            textToSpeech = null
        }
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->

            if (granted) {
                startVoiceRecognition(
                    speechRecognizer
                ) {
                    isListening = it
                }
            } else {
                recognizedText =
                    "माइक्रोफोन की अनुमति आवश्यक है।"
            }
        }

    DisposableEffect(context) {

        if (SpeechRecognizer.isRecognitionAvailable(context)) {

            val recognizer =
                SpeechRecognizer.createSpeechRecognizer(context)

            speechRecognizer = recognizer

            recognizer.setRecognitionListener(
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
                        recognizedText =
                            "आवाज पहचानने में समस्या हुई। फिर प्रयास करें।"
                    }

                    override fun onResults(results: Bundle?) {

                        isListening = false

                        val result = results
                            ?.getStringArrayList(
                                SpeechRecognizer.RESULTS_RECOGNITION
                            )
                            ?.firstOrNull()

                        if (!result.isNullOrBlank()) {

                            recognizedText = result

                            conversation.add(
                                ChatMessage(result, true)
                            )

                            isLoading = true

                            requestRaneAI(conversation) { answer ->

                                aiAnswer = answer

                                conversation.add(
                                    ChatMessage(answer, false)
                                )

                                isLoading = false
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
        }

        onDispose {
            speechRecognizer?.destroy()
            speechRecognizer = null
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF10131C))
            .padding(20.dp)
    ) {

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {

            TextButton(onClick = onBack) {
                Text("← वापस", color = Color.White)
            }

            Spacer(modifier = Modifier.width(12.dp))

            Text(
                text = "R@NE AI Voice",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentAlignment = Alignment.Center
        ) {

            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {

                Text(
                    text = if (isListening) {
                        "सुन रहा हूँ..."
                    } else {
                        "आपकी आवाज़ का इंतज़ार है"
                    },
                    color = Color.White,
                    fontSize = 20.sp
                )

                Spacer(modifier = Modifier.height(20.dp))

                Surface(
                    modifier = Modifier.size(130.dp),
                    shape = CircleShape,
                    color = purple
                ) {

                    Box(
                        contentAlignment = Alignment.Center
                    ) {

                        Text(
                            text = "R",
                            color = Color.White,
                            fontSize = 65.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                Spacer(modifier = Modifier.height(20.dp))

                Text(
                    text = recognizedText,
                    color = Color.LightGray,
                    fontSize = 16.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(16.dp))

                if (isLoading) {

                    CircularProgressIndicator(
                        color = purple
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    Text(
                        text = "R@NE AI जवाब तैयार कर रहा है...",
                        color = Color.White
                    )
                }

                if (aiAnswer.isNotBlank()) {

                    Text(
                        text = aiAnswer,
                        color = Color.White,
                        fontSize = 16.sp,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Button(
                        onClick = {
                            textToSpeech?.speak(
                                aiAnswer,
                                TextToSpeech.QUEUE_FLUSH,
                                null,
                                "RANE_AI_REPLY"
                            )
                        },
                        enabled = ttsReady
                    ) {
                        Text("जवाब सुनें")
                    }
                }
            }
        }
    }
}

private fun startVoiceRecognition(
    recognizer: SpeechRecognizer?,
    onListening: (Boolean) -> Unit
) {

    if (recognizer == null) {
        onListening(false)
        return
    }

    try {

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
                RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
                "hi-IN"
            )

            putExtra(
                RecognizerIntent.EXTRA_MAX_RESULTS,
                1
            )
        }

        recognizer.startListening(intent)
        onListening(true)

    } catch (e: Exception) {

        onListening(false)
    }
}

@Composable
private fun FeatureScreen(
    title: String,
    message: String,
    onBack: () -> Unit
) {

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF10131C))
            .padding(20.dp)
    ) {

        TextButton(
            onClick = onBack
        ) {
            Text(
                text = "← वापस",
                color = Color.White
            )
        }

        Spacer(
            modifier = Modifier.height(25.dp)
        )

        Text(
            text = title,
            color = Color.White,
            fontSize = 26.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(
            modifier = Modifier.height(15.dp)
        )

        Text(
            text = message,
            color = Color.LightGray,
            fontSize = 16.sp
        )
    }
}

