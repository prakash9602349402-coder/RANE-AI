package com.rane.ai

import android.Manifest
import android.content.Context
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
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID

private const val RANE_API_BASE =
    "https://rane-ai.prakash9602349402.workers.dev/api"

private const val PREFS_NAME = "rane_ai_settings"
private const val USER_ID_KEY = "rane_user_id"
private const val CONVERSATION_ID_KEY = "rane_conversation_id"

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

data class ConversationItem(
    val conversationId: String,
    val title: String,
    val updatedAt: String = ""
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

        window.statusBarColor =
            android.graphics.Color.rgb(16, 19, 28)

        window.navigationBarColor =
            android.graphics.Color.rgb(16, 19, 28)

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

    var currentScreen by remember {
        mutableStateOf("main")
    }

    var avatar by remember {
        mutableStateOf(AvatarProfile())
    }

    var waveSettings by remember {
        mutableStateOf(WaveSettings())
    }

    val messages = remember {
        mutableStateListOf<ChatMessage>()
    }

    val conversations = remember {
        mutableStateListOf<ConversationItem>()
    }

    var userId by remember {
        mutableStateOf("")
    }

    var conversationId by remember {
        mutableStateOf("")
    }

    var messageInput by remember {
        mutableStateOf("")
    }

    var isListening by remember {
        mutableStateOf(false)
    }

    var isSpeaking by remember {
        mutableStateOf(false)
    }

    var isLoading by remember {
        mutableStateOf(false)
    }

    var voiceStatus by remember {
        mutableStateOf("तैयार हूँ")
    }

    var attachmentStatus by remember {
        mutableStateOf("")
    }

    var speechRecognizer by remember {
        mutableStateOf<SpeechRecognizer?>(null)
    }

    var ttsEngine by remember {
        mutableStateOf<TextToSpeech?>(null)
    }

    val preferences = remember {
        context.getSharedPreferences(
            PREFS_NAME,
            Context.MODE_PRIVATE
        )
    }

    val permissionLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.RequestPermission()
        ) { granted ->
            if (granted) {
                startVoiceRecognition(
                    speechRecognizer,
                    context,
                    avatar.language
                )
                isListening = true
                voiceStatus = "सुन रहा हूँ..."
            } else {
                voiceStatus =
                    "माइक्रोफोन अनुमति आवश्यक है"
            }
        }

    val imagePicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri ->
            if (uri != null) {
                attachmentStatus = "फोटो चुनी गई है"
            }
        }

    val videoPicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.GetContent()
        ) { uri ->
            if (uri != null) {
                attachmentStatus = "वीडियो चुना गया है"
            }
        }

    val filePicker =
        rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                attachmentStatus = "फ़ाइल चुनी गई है"
            }
        }

    fun saveConversationId(id: String) {
        conversationId = id
        preferences.edit()
            .putString(CONVERSATION_ID_KEY, id)
            .apply()
    }

    fun stopSpeaking() {
        ttsEngine?.stop()
        isSpeaking = false
    }
    fun speakAnswer(text: String) {
        val cleanText = cleanSpeechText(text)
        val engine = ttsEngine ?: return

        if (cleanText.isNotBlank()) {
            stopSpeaking()
            engine.speak(
                cleanText,
                TextToSpeech.QUEUE_FLUSH,
                null,
                "RANE_AI_REPLY"
            )
        }
    }

    fun sendMessage(text: String) {
        val cleanMessage = text.trim()

        if (
            cleanMessage.isEmpty() ||
            isLoading ||
            userId.isBlank() ||
            conversationId.isBlank()
        ) return

        messages.add(
            ChatMessage(
                text = cleanMessage,
                isUser = true
            )
        )

        messageInput = ""
        isLoading = true
        voiceStatus = "जवाब तैयार हो रहा है..."

        scope.launch {
            try {
                val answer = sendRaneMessage(
                    userId = userId,
                    conversationId = conversationId,
                    messages = messages.toList()
                )

                messages.add(
                    ChatMessage(
                        text = answer,
                        isUser = false
                    )
                )

                voiceStatus = "तैयार हूँ"
                speakAnswer(answer)

                val updated =
                    loadRaneConversations(userId)

                conversations.clear()
                conversations.addAll(updated)

            } catch (error: Exception) {
                voiceStatus = "कनेक्शन में समस्या हुई"

                messages.add(
                    ChatMessage(
                        text = "R@NE AI से कनेक्शन नहीं हो पाया। इंटरनेट जाँचकर दोबारा प्रयास करें।",
                        isUser = false
                    )
                )
            } finally {
                isLoading = false
            }
        }
    }

    fun openConversation(id: String) {
        if (id.isBlank() || userId.isBlank()) return

        scope.launch {
            try {
                isLoading = true

                val loadedMessages =
                    loadRaneMessages(userId, id)

                messages.clear()
                messages.addAll(loadedMessages)

                saveConversationId(id)
                currentScreen = "main"
                voiceStatus = "पुरानी बातचीत खुल गई"

            } catch (error: Exception) {
                voiceStatus =
                    "पुरानी बातचीत लोड नहीं हो सकी"
            } finally {
                isLoading = false
            }
        }
    }

    fun createNewChat() {
        if (userId.isBlank()) {
            voiceStatus = "यूज़र कनेक्शन तैयार हो रहा है"
            return
        }

        scope.launch {
            try {
                isLoading = true

                val newId = createRaneConversation(
                    userId = userId,
                    title = "New Chat"
                )

                messages.clear()
                saveConversationId(newId)
                currentScreen = "main"
                voiceStatus = "नई बातचीत तैयार है"

                val updated =
                    loadRaneConversations(userId)

                conversations.clear()
                conversations.addAll(updated)

            } catch (error: Exception) {
                voiceStatus = "नई बातचीत नहीं बन सकी"
            } finally {
                isLoading = false
            }
        }
    }
    DisposableEffect(context) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                engineLanguageSetup(
                    ttsEngine,
                    avatar
                )
            }
        }

        ttsEngine = engine

        engine.setOnUtteranceProgressListener(
            object : UtteranceProgressListener() {
                override fun onStart(id: String?) {
                    isSpeaking = true
                }

                override fun onDone(id: String?) {
                    isSpeaking = false
                }

                override fun onError(id: String?) {
                    isSpeaking = false
                }
            }
        )

        val recognizer =
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                SpeechRecognizer.createSpeechRecognizer(context)
            } else {
                null
            }

        speechRecognizer = recognizer

        recognizer?.setRecognitionListener(
            object : RecognitionListener {

                override fun onReadyForSpeech(params: Bundle?) {
                    voiceStatus = "सुन रहा हूँ..."
                    isListening = true
                }

                override fun onBeginningOfSpeech() {}

                override fun onRmsChanged(rmsdB: Float) {}

                override fun onBufferReceived(buffer: ByteArray?) {}

                override fun onEndOfSpeech() {
                    isListening = false
                    voiceStatus = "जवाब तैयार हो रहा है..."
                }

                override fun onError(error: Int) {
                    isListening = false
                    voiceStatus = "आवाज़ पहचानने में समस्या हुई"
                }

                override fun onResults(results: Bundle?) {
                    isListening = false

                    val spokenText = results
                        ?.getStringArrayList(
                            SpeechRecognizer.RESULTS_RECOGNITION
                        )
                        ?.firstOrNull()

                    if (!spokenText.isNullOrBlank()) {
                        sendMessage(spokenText)
                    } else {
                        voiceStatus = "आवाज़ समझ नहीं आई"
                    }
                }

                override fun onPartialResults(results: Bundle?) {}

                override fun onEvent(
                    eventType: Int,
                    params: Bundle?
                ) {}
            }
        )

        onDispose {
            recognizer?.destroy()
            engine.stop()
            engine.shutdown()
            speechRecognizer = null
            ttsEngine = null
        }
    }

    LaunchedEffect(Unit) {
        try {
            val savedId = preferences.getString(
                USER_ID_KEY,
                null
            )

            val activeUserId = initializeRaneUser(savedId)
            userId = activeUserId

            preferences.edit()
                .putString(USER_ID_KEY, activeUserId)
                .apply()

            val loadedConversations =
                loadRaneConversations(activeUserId)

            conversations.clear()
            conversations.addAll(loadedConversations)

            if (loadedConversations.isNotEmpty()) {
                val savedConversation =
                    preferences.getString(
                        CONVERSATION_ID_KEY,
                        null
                    )

                val selected = loadedConversations.firstOrNull {
                    it.conversationId == savedConversation
                } ?: loadedConversations.first()

                openConversation(selected.conversationId)
            } else {
                createNewChat()
            }

        } catch (error: Exception) {
            voiceStatus = "सर्वर से कनेक्शन नहीं हो पाया"
        }
    }
    when (currentScreen) {
        "main" -> MainScreen(
            messages = messages,
            messageInput = messageInput,
            onMessageChange = {
                messageInput = it
            },
            isListening = isListening,
            isSpeaking = isSpeaking,
            isLoading = isLoading,
            voiceStatus = voiceStatus,
            avatar = avatar,
            waveSettings = waveSettings,
            conversations = conversations,
            attachmentStatus = attachmentStatus,
            onSend = {
                sendMessage(messageInput)
            },
            onVoice = {
                if (isListening) {
                    speechRecognizer?.stopListening()
                    isListening = false
                    voiceStatus = "तैयार हूँ"
                } else {
                    stopSpeaking()

                    if (
                        ContextCompat.checkSelfPermission(
                            context,
                            Manifest.permission.RECORD_AUDIO
                        ) == PackageManager.PERMISSION_GRANTED
                    ) {
                        startVoiceRecognition(
                            speechRecognizer,
                            context,
                            avatar.language
                        )
                        isListening = true
                    } else {
                        permissionLauncher.launch(
                            Manifest.permission.RECORD_AUDIO
                        )
                    }
                }
            },
            onAvatar = {
                currentScreen = "avatar"
            },
            onWaves = {
                currentScreen = "waves"
            },
            onHistory = {
                currentScreen = "history"
            },
            onNewChat = {
                createNewChat()
            },
            onStopSpeaking = {
                stopSpeaking()
            },
            onPhoto = {
                imagePicker.launch("image/*")
            },
            onVideo = {
                videoPicker.launch("video/*")
            },
            onFile = {
                filePicker.launch(arrayOf("*/*"))
            }
        )

        "avatar" -> AvatarStudio(
            avatar = avatar,
            onAvatarChange = {
                avatar = it
                ttsEngine?.let { engine ->
                    engineLanguageSetup(engine, avatar)
                }
            },
            onBack = {
                currentScreen = "main"
            }
        )

        "waves" -> WaveStudio(
            settings = waveSettings,
            onSettingsChange = {
                waveSettings = it
            },
            onBack = {
                currentScreen = "main"
            }
        )

        "history" -> HistoryStudio(
            conversations = conversations,
            onOpenConversation = {
                openConversation(it)
            },
            onBack = {
                currentScreen = "main"
            }
        )
    }
}
private suspend fun initializeRaneUser(
    savedId: String?
): String = withContext(Dispatchers.IO) {

    val body = JSONObject().apply {
        if (!savedId.isNullOrBlank()) {
            put("user_id", savedId)
        }
        put("display_name", "R@NE AI User")
    }

    val response = raneApiRequest(
        method = "POST",
        path = "/users",
        body = body
    )

    response.getString("user_id")
}

private suspend fun createRaneConversation(
    userId: String,
    title: String
): String = withContext(Dispatchers.IO) {

    val body = JSONObject().apply {
        put("user_id", userId)
        put("title", title)
    }

    val response = raneApiRequest(
        method = "POST",
        path = "/conversations",
        body = body
    )

    response.getString("conversation_id")
}

private suspend fun loadRaneConversations(
    userId: String
): List<ConversationItem> = withContext(Dispatchers.IO) {

    val encodedId = URLEncoder.encode(
        userId,
        "UTF-8"
    )

    val response = raneApiRequest(
        method = "GET",
        path = "/conversations?user_id=$encodedId"
    )

    val array = response.getJSONArray("conversations")
    val result = mutableListOf<ConversationItem>()

    for (index in 0 until array.length()) {
        val item = array.getJSONObject(index)

        result.add(
            ConversationItem(
                conversationId = item.getString("conversation_id"),
                title = item.optString("title", "New Chat"),
                updatedAt = item.optString("updated_at", "")
            )
        )
    }

    result
}

private suspend fun loadRaneMessages(
    userId: String,
    conversationId: String
): List<ChatMessage> = withContext(Dispatchers.IO) {

    val encodedUser = URLEncoder.encode(
        userId,
        "UTF-8"
    )

    val encodedConversation = URLEncoder.encode(
        conversationId,
        "UTF-8"
    )

    val response = raneApiRequest(
        method = "GET",
        path = "/messages?user_id=$encodedUser&conversation_id=$encodedConversation"
    )

    val array = response.getJSONArray("messages")
    val result = mutableListOf<ChatMessage>()

    for (index in 0 until array.length()) {
        val item = array.getJSONObject(index)
        val role = item.optString("role")

        if (role == "user" || role == "assistant") {
            result.add(
                ChatMessage(
                    text = item.optString("content"),
                    isUser = role == "user"
                )
            )
        }
    }

    result
}
private suspend fun sendRaneMessage(
    userId: String,
    conversationId: String,
    messages: List<ChatMessage>
): String = withContext(Dispatchers.IO) {

    val messageArray = JSONArray()

    messages.takeLast(18).forEach { message ->
        messageArray.put(
            JSONObject().apply {
                put(
                    "role",
                    if (message.isUser) "user" else "assistant"
                )
                put("content", message.text)
            }
        )
    }

    val body = JSONObject().apply {
        put("user_id", userId)
        put("conversation_id", conversationId)
        put("messages", messageArray)
    }

    val response = raneApiRequest(
        method = "POST",
        path = "/chat",
        body = body
    )

    val answer = response.optString("reply").trim()

    if (answer.isBlank()) {
        throw Exception("AI से खाली जवाब मिला")
    }

    answer
}

private suspend fun raneApiRequest(
    method: String,
    path: String,
    body: JSONObject? = null
): JSONObject = withContext(Dispatchers.IO) {

    val connection = (
        URL("$RANE_API_BASE$path").openConnection()
        as HttpURLConnection
    )

    try {
        connection.requestMethod = method
        connection.connectTimeout = 15000
        connection.readTimeout = 45000
        connection.setRequestProperty(
            "Accept",
            "application/json"
        )
        connection.setRequestProperty(
            "Content-Type",
            "application/json; charset=UTF-8"
        )

        if (body != null) {
            connection.doOutput = true

            connection.outputStream.use { output ->
                output.write(
                    body.toString().toByteArray(Charsets.UTF_8)
                )
            }
        }

        val statusCode = connection.responseCode

        val responseText = (
            if (statusCode in 200..299) {
                connection.inputStream
            } else {
                connection.errorStream
            }
        )?.bufferedReader(Charsets.UTF_8)?.use {
            it.readText()
        } ?: ""

        if (statusCode !in 200..299) {
            throw Exception(
                "Server error: $statusCode $responseText"
            )
        }

        val json = JSONObject(responseText)

        if (!json.optBoolean("success", false)) {
            throw Exception(
                json.optString(
                    "error",
                    "Server request failed"
                )
            )
        }

        json

    } finally {
        connection.disconnect()
    }
}
private fun cleanSpeechText(text: String): String {
    return text
        .replace(Regex("```[\\s\\S]*?```"), " ")
        .replace(Regex("`([^`]*)`"), "$1")
        .replace(Regex("!\\[[^]]*\\]\\([^)]*\\)"), " ")
        .replace(Regex("\\[([^]]+)]\\([^)]*\\)"), "$1")
        .replace(Regex("(?m)^\\s{0,3}#{1,6}\\s*"), "")
        .replace(Regex("[*_~>#|]"), " ")
        .replace(
            Regex("[\\p{So}\\p{Sk}\\uFE0F\\u200D]"),
            " "
        )
        .replace(Regex("\\s+"), " ")
        .trim()
}

private fun engineLanguageSetup(
    engine: TextToSpeech?,
    avatar: AvatarProfile
) {
    engine ?: return

    val locale = when (avatar.language) {
        "English" -> Locale("en", "IN")
        "Marwari" -> Locale("hi", "IN")
        else -> Locale("hi", "IN")
    }

    val result = engine.setLanguage(locale)

    if (
        result == TextToSpeech.LANG_MISSING_DATA ||
        result == TextToSpeech.LANG_NOT_SUPPORTED
    ) {
        engine.setLanguage(Locale.getDefault())
    }

    engine.setSpeechRate(avatar.voiceSpeed)
    engine.setPitch(avatar.voicePitch)
}

private fun startVoiceRecognition(
    recognizer: SpeechRecognizer?,
    context: Context,
    language: String
) {
    recognizer ?: return

    val locale = when (language) {
        "English" -> "en-IN"
        "Marwari" -> "hi-IN"
        else -> "hi-IN"
    }

    val intent = Intent(
        RecognizerIntent.ACTION_RECOGNIZE_SPEECH
    ).apply {
        putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_MODEL,
            RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
        )
        putExtra(
            RecognizerIntent.EXTRA_LANGUAGE,
            locale
        )
        putExtra(
            RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE,
            locale
        )
        putExtra(
            RecognizerIntent.EXTRA_MAX_RESULTS,
            3
        )
        putExtra(
            RecognizerIntent.EXTRA_PARTIAL_RESULTS,
            true
        )
    }

    try {
        recognizer.startListening(intent)
    } catch (error: Exception) {
        android.util.Log.e(
            "RANE_AI",
            "Voice recognition start failed",
            error
        )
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
    conversations: SnapshotStateList<ConversationItem>,
    attachmentStatus: String,
    onSend: () -> Unit,
    onVoice: () -> Unit,
    onAvatar: () -> Unit,
    onWaves: () -> Unit,
    onHistory: () -> Unit,
    onNewChat: () -> Unit,
    onStopSpeaking: () -> Unit,
    onPhoto: () -> Unit,
    onVideo: () -> Unit,
    onFile: () -> Unit
) {
    val listState =
        androidx.compose.foundation.lazy.rememberLazyListState()

    var attachmentMenu by remember {
        mutableStateOf(false)
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(
                messages.lastIndex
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
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    "R@NE AI",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )

                Text(
                    voiceStatus,
                    color = RaneCyan,
                    fontSize = 12.sp
                )
            }

            TextButton(onClick = onNewChat) {
                Text("＋ नया चैट", color = RaneCyan)
            }

            TextButton(onClick = onHistory) {
                Text("इतिहास", color = Color.White)
            }

            IconButton(onClick = onAvatar) {
                Icon(
                    Icons.Default.MoreVert,
                    contentDescription = "Avatar Studio",
                    tint = Color.White
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp),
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

        TextButton(
            onClick = onWaves,
            modifier = Modifier.align(Alignment.End)
        ) {
            Text("〰 Wave Settings", color = RaneCyan)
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
                        "PICASSU जवाब तैयार कर रहा है...",
                        color = RaneCyan,
                        fontSize = 13.sp
                    )
                }
            }
        }

        if (attachmentStatus.isNotBlank()) {
            Text(
                attachmentStatus,
                color = RaneCyan,
                fontSize = 12.sp
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(28.dp))
                .background(RaneCard)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box {
                IconButton(
                    onClick = {
                        attachmentMenu = true
                    }
                ) {
                    Icon(
                        Icons.Default.Add,
                        contentDescription = "Attachment",
                        tint = RaneCyan
                    )
                }

                DropdownMenu(
                    expanded = attachmentMenu,
                    onDismissRequest = {
                        attachmentMenu = false
                    }
                ) {
                    DropdownMenuItem(
                        text = { Text("📷 फोटो / गैलरी") },
                        onClick = {
                            attachmentMenu = false
                            onPhoto()
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("🎬 वीडियो") },
                        onClick = {
                            attachmentMenu = false
                            onVideo()
                        }
                    )

                    DropdownMenuItem(
                        text = { Text("📎 फ़ाइल") },
                        onClick = {
                            attachmentMenu = false
                            onFile()
                        }
                    )
                }
            }

            BasicTextField(
                value = messageInput,
                onValueChange = onMessageChange,
                modifier = Modifier.weight(1f),
                textStyle = TextStyle(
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
                                color = Color.Gray
                            )
                        }
                        innerTextField()
                    }
                }
            )

            IconButton(
                onClick = onVoice
            ) {
                Icon(
                    Icons.Default.Mic,
                    contentDescription = "Voice",
                    tint = if (isListening) {
                        RaneCyan
                    } else {
                        Color.White
                    }
                )
            }

            IconButton(
                onClick = onSend,
                enabled = !isLoading && messageInput.isNotBlank()
            ) {
                Icon(
                    Icons.Default.Send,
                    contentDescription = "Send",
                    tint = RaneCyan
                )
            }
        }

        if (isSpeaking) {
            TextButton(
                onClick = onStopSpeaking,
                modifier = Modifier.align(Alignment.End)
            ) {
                Text("आवाज़ रोकें", color = RaneCyan)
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
                .padding(12.dp)
        ) {
            Text(
                text = if (message.isUser) "आप" else "PICASSU",
                color = RaneCyan,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            )

            Spacer(modifier = Modifier.height(5.dp))

            Text(
                text = message.text,
                color = Color.White,
                fontSize = 15.sp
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
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Canvas(
            modifier = Modifier.size(
                width = 150.dp,
                height = 175.dp
            )
        ) {
            val centerX = size.width / 2f
            val headTop = 12.dp.toPx()
            val headWidth = 88.dp.toPx()
            val headHeight = 85.dp.toPx()

            drawRoundRect(
                color = Color(0xFF29394B),
                topLeft = Offset(
                    centerX - headWidth / 2,
                    headTop
                ),
                size = Size(headWidth, headHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    22.dp.toPx()
                )
            )

            drawRoundRect(
                color = RaneCyan,
                topLeft = Offset(
                    centerX - headWidth / 2,
                    headTop
                ),
                size = Size(headWidth, headHeight),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    22.dp.toPx()
                ),
                style = Stroke(width = 2.dp.toPx())
            )

            val eyeY = headTop + 38.dp.toPx()
            val eyeOffset = 22.dp.toPx()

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
                    centerX - 13.dp.toPx(),
                    headTop + 62.dp.toPx()
                ),
                end = Offset(
                    centerX + 13.dp.toPx(),
                    headTop + 62.dp.toPx()
                ),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round
            )

            drawRoundRect(
                color = Color(0xFF29394B),
                topLeft = Offset(
                    centerX - 53.dp.toPx(),
                    headTop + headHeight + 8.dp.toPx()
                ),
                size = Size(
                    106.dp.toPx(),
                    65.dp.toPx()
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    24.dp.toPx()
                )
            )

            drawRoundRect(
                color = RaneCyan,
                topLeft = Offset(
                    centerX - 53.dp.toPx(),
                    headTop + headHeight + 8.dp.toPx()
                ),
                size = Size(
                    106.dp.toPx(),
                    65.dp.toPx()
                ),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(
                    24.dp.toPx()
                ),
                style = Stroke(width = 2.dp.toPx())
            )
        }

        Text(
            text = name,
            color = RaneCyan,
            fontSize = 15.sp,
            fontWeight = FontWeight.Bold
        )

        Text(
            text = type,
            color = Color.LightGray,
            fontSize = 11.sp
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

    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = (2f * Math.PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = (
                    3000 / settings.speed.coerceAtLeast(0.2f)
                ).toInt(),
                easing = LinearEasing
            ),
            repeatMode = RepeatMode.Restart
        ),
        label = "WavePhase"
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(220.dp)
    ) {
        val centerY = size.height / 2f
        val amplitude = settings.height.dp.toPx()
        val waveCount = settings.count.coerceIn(1, 8)

        for (wave in 0 until waveCount) {
            val path = Path()
            val offset = wave * 0.65f
            val strength = if (active) {
                1f
            } else {
                0.25f
            }

            for (step in 0..120) {
                val x = size.width * step / 120f

                val normalizedX =
                    x / size.width * 2f * Math.PI.toFloat()

                val y = centerY +
                    kotlin.math.sin(
                        normalizedX * 2f + phase + offset
                    ) * amplitude * strength *
                    (1f - wave * 0.09f)

                if (step == 0) {
                    path.moveTo(x, y)
                } else {
                    path.lineTo(x, y)
                }
            }

            drawPath(
                path = path,
                color = settings.color.copy(
                    alpha = if (settings.glow) {
                        0.35f
                    } else {
                        0.85f
                    }
                ),
                style = Stroke(
                    width = settings.thickness.dp.toPx(),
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
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                color = RaneCyan,
                fontWeight = FontWeight.Bold
            )
        }

        AvatarFigure(
            avatar = avatar,
            modifier = Modifier
                .fillMaxWidth()
                .height(180.dp)
        )

        OutlinedTextField(
            value = avatar.name,
            onValueChange = {
                onAvatarChange(avatar.copy(name = it))
            },
            label = { Text("Avatar का नाम") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Text("Avatar का प्रकार", color = RaneCyan)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Robot", "Human", "Hybrid", "Cartoon").forEach { type ->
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
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            listOf("Male", "Female").forEach { gender ->
                FilterChip(
                    selected = avatar.gender == gender,
                    onClick = {
                        onAvatarChange(avatar.copy(gender = gender))
                    },
                    label = { Text(gender) }
                )
            }
        }

        Text("आयु वर्ग", color = RaneCyan)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Child", "Young Adult", "Elderly").forEach { age ->
                FilterChip(
                    selected = avatar.ageGroup == age,
                    onClick = {
                        onAvatarChange(avatar.copy(ageGroup = age))
                    },
                    label = { Text(age) }
                )
            }
        }

        Text("व्यक्तित्व", color = RaneCyan)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Serious", "Friendly", "Professional").forEach { style ->
                FilterChip(
                    selected = avatar.personality == style,
                    onClick = {
                        onAvatarChange(avatar.copy(personality = style))
                    },
                    label = { Text(style) }
                )
            }
        }

        Text("आवाज़ की गहराई", color = RaneCyan)
        Slider(
            value = avatar.voicePitch,
            onValueChange = {
                onAvatarChange(avatar.copy(voicePitch = it))
            },
            valueRange = 0.5f..1.5f
        )

        Text("बोलने की गति", color = RaneCyan)
        Slider(
            value = avatar.voiceSpeed,
            onValueChange = {
                onAvatarChange(avatar.copy(voiceSpeed = it))
            },
            valueRange = 0.5f..1.5f
        )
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
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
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
                "WAVE STUDIO",
                color = RaneCyan,
                fontWeight = FontWeight.Bold
            )
        }

        Text(
            "Sound Wave Preview",
            color = Color.White,
            fontWeight = FontWeight.Bold
        )

        HorizontalSoundWaves(
            settings = settings,
            activityLevel = 0.75f,
            modifier = Modifier
                .fillMaxWidth()
                .height(150.dp)
        )

        Text("Wave का रंग", color = RaneCyan)

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            listOf(
                RaneCyan,
                Color(0xFF9B59F6),
                Color(0xFF00E676),
                Color(0xFFFF9800),
                Color(0xFFFF4081),
                Color.White
            ).forEach { color ->
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(color)
                        .clickable {
                            onSettingsChange(settings.copy(color = color))
                        }
                )
            }
        }

        Text(
            "Animation की गति: ${"%.1f".format(settings.speed)}",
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
            "Wave की ऊँचाई: ${settings.height.toInt()}",
            color = Color.White
        )

        Slider(
            value = settings.height,
            onValueChange = {
                onSettingsChange(settings.copy(height = it))
            },
            valueRange = 20f..120f
        )

        Text(
            "Wave की संख्या: ${settings.count}",
            color = Color.White
        )

        Slider(
            value = settings.count.toFloat(),
            onValueChange = {
                onSettingsChange(settings.copy(count = it.toInt()))
            },
            valueRange = 2f..10f,
            steps = 7
        )

        Text(
            "लाइन की मोटाई: ${"%.1f".format(settings.thickness)}",
            color = Color.White
        )

        Slider(
            value = settings.thickness,
            onValueChange = {
                onSettingsChange(settings.copy(thickness = it))
            },
            valueRange = 1f..6f
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Glow Effect", color = Color.White)
            Spacer(modifier = Modifier.weight(1f))
            Switch(
                checked = settings.glow,
                onCheckedChange = {
                    onSettingsChange(settings.copy(glow = it))
                }
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Automatic Animation", color = Color.White)
            Spacer(modifier = Modifier.weight(1f))
            Switch(
                checked = settings.automatic,
                onCheckedChange = {
                    onSettingsChange(settings.copy(automatic = it))
                }
            )
        }
    }
}
@Composable
fun HistoryStudio(
    conversations: List<ConversationItem>,
    currentConversationId: String,
    onOpenConversation: (String) -> Unit,
    onNewChat: () -> Unit,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(RaneBackground)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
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
                "CHAT HISTORY",
                color = RaneCyan,
                fontWeight = FontWeight.Bold
            )
        }

        Button(
            onClick = onNewChat,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.buttonColors(
                containerColor = RanePurple
            )
        ) {
            Text("+ नई बातचीत")
        }

        if (conversations.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    "अभी कोई पुरानी बातचीत नहीं है।",
                    color = Color.LightGray
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(
                    items = conversations,
                    key = { it.conversationId }
                ) { conversation ->
                    val isSelected =
                        conversation.conversationId == currentConversationId

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onOpenConversation(
                                    conversation.conversationId
                                )
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) {
                                RanePurple.copy(alpha = 0.35f)
                            } else {
                                RaneCard
                            }
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = conversation.title,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )

                            if (conversation.updatedAt.isNotBlank()) {
                                Text(
                                    text = conversation.updatedAt,
                                    color = Color.LightGray,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
