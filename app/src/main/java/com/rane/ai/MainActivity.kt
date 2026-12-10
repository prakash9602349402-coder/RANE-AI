package com.rane.ai

import android.Manifest
import android.content.Intent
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
                        "Settings",
                        "यहाँ R@NE AI की सेटिंग और नियंत्रण मिलेंगे।"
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
            "R@NE AI",
            fontSize = 38.sp,
            fontWeight = FontWeight.Bold
        )

        Spacer(Modifier.height(24.dp))

        Text(
            "आपका AI सहायक तैयार हो रहा है",
            fontSize = 20.sp,
            fontWeight = FontWeight.SemiBold
        )

        Spacer(Modifier.height(48.dp))

        Button(
            onClick = onStart,
            shape = RoundedCornerShape(50.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = purple
            )
        ) {
            Text(
                "शुरू करें",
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

        Spacer(Modifier.height(24.dp))

        Text(
            "R@NE AI",
            fontSize = 34.sp,
            fontWeight = FontWeight.Bold,
            color = purple
        )

        Text(
            "आपका व्यक्तिगत AI सहायक",
            fontSize = 17.sp
        )

        Spacer(Modifier.height(12.dp))

        DashboardCard(
            "💬",
            "AI Chat",
            "AI से बातचीत करें",
            onChat
        )

        DashboardCard(
            "🎙️",
            "Voice Assistant",
            "आवाज़ से सहायक चलाएँ",
            onVoice
        )

        DashboardCard(
            "⚙️",
            "Settings",
            "सहायक की सेटिंग",
            onSettings
        )

        Spacer(Modifier.weight(1f))

        Text(
            "R@NE AI • Version 1.0",
            modifier = Modifier.align(
                Alignment.CenterHorizontally
            ),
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
                symbol,
                fontSize = 32.sp
            )

            Spacer(Modifier.width(18.dp))

            Column(
                modifier = Modifier.weight(1f)
            ) {

                Text(
                    title,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    description,
                    fontSize = 14.sp,
                    color = Color.Gray
                )
            }

            Text(
                "›",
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

    var input by remember {
        mutableStateOf("")
    }

    var isSending by remember {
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
                "‹",
                color = Color.White,
                fontSize = 32.sp,
                modifier = Modifier.clickable {
                    onBack()
                }
            )

            Spacer(Modifier.width(16.dp))

            Column {

                Text(
                    "R@NE AI Chat",
                    color = Color.White,
                    fontSize = 21.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    "आपका AI सहायक",
                    color = Color.White
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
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

                    Box(
                        modifier = Modifier
                            .widthIn(max = 300.dp)
                            .background(
                                if (message.isUser) {
                                    purple
                                } else {
                                    Color.White
                                },
                                RoundedCornerShape(16.dp)
                            )
                            .padding(14.dp)
                    ) {

                        Text(
                            message.text,
                            color = if (message.isUser) {
                                Color.White
                            } else {
                                Color.DarkGray
                            },
                            fontSize = 16.sp
                        )
                    }
                }
            }

            if (isSending) {
                item {
                    Text(
                        "R@NE AI जवाब तैयार कर रहा है...",
                        color = Color.Gray,
                        modifier = Modifier.padding(8.dp)
                    )
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White)
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {

            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it
                },
                modifier = Modifier.weight(1f),
                placeholder = {
                    Text("अपना संदेश लिखें...")
                },
                shape = RoundedCornerShape(24.dp),
                maxLines = 4,
                keyboardOptions = KeyboardOptions(
                    imeAction = ImeAction.Send
                ),
                keyboardActions = KeyboardActions(
                    onSend = {
                        if (
                            input.isNotBlank() &&
                            !isSending
                        ) {
                            sendChatMessage(
                                input,
                                messages
                            ) {
                                isSending = it
                            }

                            input = ""
                        }
                    }
                )
            )

            Spacer(Modifier.width(8.dp))

            Button(
                enabled = input.isNotBlank() && !isSending,
                onClick = {

                    if (
                        input.isNotBlank() &&
                        !isSending
                    ) {

                        sendChatMessage(
                            input,
                            messages
                        ) {
                            isSending = it
                        }

                        input = ""
                    }
                },
                shape = RoundedCornerShape(50.dp),
                contentPadding = PaddingValues(14.dp)
            ) {
                Text(
                    "➤",
                    fontSize = 20.sp
                )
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

    val requestMessages = org.json.JSONArray()

    requestMessages.put(
        org.json.JSONObject()
            .put("role", "system")
            .put(
                "content",
                "आप R@NE AI हैं। हमेशा विनम्रता से हिंदी में उत्तर दें। उपयोगकर्ता को आप कहकर संबोधित करें।"
            )
    )

    history.takeLast(18).forEach { message ->

        requestMessages.put(
            org.json.JSONObject()
                .put(
                    "role",
                    if (message.isUser) {
                        "user"
                    } else {
                        "assistant"
                    }
                )
                .put("content", message.text)
        )
    }

    val requestBody = org.json.JSONObject()
        .put("messages", requestMessages)
        .toString()

    Thread {

        var connection: HttpURLConnection? = null

        val answer = try {

            connection = URL(
                "https://rane-ai.prakash9602349402.workers.dev/api/chat"
            ).openConnection() as HttpURLConnection

            connection.requestMethod = "POST"
            connection.connectTimeout = 15000
            connection.readTimeout = 60000
            connection.doOutput = true

            connection.setRequestProperty(
                "Content-Type",
                "application/json"
            )

            connection.outputStream.use { output ->

                output.write(
                    requestBody.toByteArray(Charsets.UTF_8)
                )
            }

            val responseCode = connection.responseCode

            val responseText = if (responseCode in 200..299) {

                connection.inputStream
                    .bufferedReader()
                    .use { it.readText() }

            } else {

                connection.errorStream
                    ?.bufferedReader()
                    ?.use { it.readText() }
                    ?: ""
            }

            val result = org.json.JSONObject(responseText)

            if (
                responseCode !in 200..299 ||
                !result.optBoolean("success", false)
            ) {

                throw Exception(
                    result.optString(
                        "error",
                        "AI सेवा से जवाब नहीं मिला।"
                    )
                )
            }

            val reply = result.optString("reply").trim()

            if (reply.isEmpty()) {
                throw Exception("AI से खाली जवाब मिला।")
            }

            reply

        } catch (error: Exception) {

            "क्षमा कीजिए, समस्या आई: ${
                error.message ?: "कनेक्शन उपलब्ध नहीं है।"
            }"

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

    var transcript by remember {
        mutableStateOf("")
    }

    var aiReply by remember {
        mutableStateOf("")
    }

    var status by remember {
        mutableStateOf(
            "माइक्रोफोन शुरू करने के लिए बटन दबाएँ।"
        )
    }

    var isListening by remember {
        mutableStateOf(false)
    }

    var isThinking by remember {
        mutableStateOf(false)
    }

    var ttsReady by remember {
        mutableStateOf(false)
    }

    var tts by remember {
        mutableStateOf<TextToSpeech?>(null)
    }

    val conversation = remember {
        mutableStateListOf<ChatMessage>()
    }

    val recognizer = remember(context) {

        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else {
            null
        }
    }

    DisposableEffect(recognizer) {

        if (recognizer != null) {

            recognizer.setRecognitionListener(
                object : RecognitionListener {

                    override fun onReadyForSpeech(
                        params: Bundle?
                    ) {
                        status = "बोलिए, R@NE AI सुन रहा है..."
                    }

                    override fun onBeginningOfSpeech() {
                        status = "आपकी आवाज सुनी जा रही है..."
                    }

                    override fun onRmsChanged(rmsdB: Float) {}

                    override fun onBufferReceived(
                        buffer: ByteArray?
                    ) {}

                    override fun onEndOfSpeech() {
                        isListening = false
                        status = "आपकी बात समझी जा रही है..."
                    }

                    override fun onError(error: Int) {
                        isListening = false
                        status = "आवाज पहचानने में समस्या हुई। दोबारा प्रयास करें।"
                    }

                    override fun onResults(results: Bundle?) {

                        isListening = false

                        val matches = results?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )

                        if (!matches.isNullOrEmpty()) {

                            transcript = matches[0]
                            aiReply = ""
                            isThinking = true

                            status = "AI से जवाब माँगा जा रहा है..."

                            conversation.add(
                                ChatMessage(transcript, true)
                            )

                            requestRaneAI(conversation) { answer ->

                                aiReply = answer

                                conversation.add(
                                    ChatMessage(answer, false)
                                )

                                isThinking = false

                                status = "R@NE AI का जवाब तैयार है।"
                            }

                        } else {

                            status = "आवाज समझ नहीं आई। फिर बोलिए।"
                        }
                    }

                    override fun onPartialResults(
                        partialResults: Bundle?
                    ) {

                        val matches = partialResults?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )

                        if (!matches.isNullOrEmpty()) {
                            transcript = matches[0]
                        }
                    }

                    override fun onEvent(
                        eventType: Int,
                        params: Bundle?
                    ) {}
                }
            )
        }

        onDispose {
            recognizer?.destroy()
        }
    }

    DisposableEffect(context) {

        val engine = TextToSpeech(context) { result ->

            if (result == TextToSpeech.SUCCESS) {

                val languageResult = tts?.setLanguage(
                    Locale("hi", "IN")
                )

                ttsReady =
                    languageResult != TextToSpeech.LANG_MISSING_DATA &&
                    languageResult != TextToSpeech.LANG_NOT_SUPPORTED
            }
        }

        tts = engine

        onDispose {

            en
