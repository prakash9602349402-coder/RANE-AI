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
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.UUID

private const val RANE_API =
    "https://rane-ai.prakash9602349402.workers.dev/api"

private const val USER_KEY = "rane_user_id"
private const val CHAT_KEY = "rane_chat_id"

private val RaneBackground = Color(0xFF10131C)
private val RaneCard = Color(0xFF1B2030)
private val RanePurple = Color(0xFF6745AC)
private val RaneCyan = Color(0xFF35D6E8)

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

data class RaneMessage(
    val id: String = UUID.randomUUID().toString(),
    val role: String = "user",
    val content: String = "",
    val timestamp: Long = System.currentTimeMillis()
)

data class RaneConversation(
    val id: String,
    val title: String,
    val updatedAt: Long = System.currentTimeMillis()
)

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

    val prefs = remember {
        context.getSharedPreferences(
            "rane_ai_preferences",
            Context.MODE_PRIVATE
        )
    }

    var userId by remember {
        mutableStateOf(
            prefs.getString(USER_KEY, "") ?: ""
        )
    }

    var conversationId by remember {
        mutableStateOf(
            prefs.getString(CHAT_KEY, "") ?: ""
        )
    }

    var status by remember {
        mutableStateOf("R@NE AI शुरू हो रहा है...")
    }

    var screen by remember {
        mutableStateOf("chat")
    }

    var avatar by remember {
        mutableStateOf(AvatarProfile())
    }

    var waveSettings by remember {
        mutableStateOf(WaveSettings())
    }

    var listening by remember {
        mutableStateOf(false)
    }

    var speaking by remember {
        mutableStateOf(false)
    }

    var loading by remember {
        mutableStateOf(false)
    }

    var inputText by remember {
        mutableStateOf("")
    }

    val messages = remember {
        mutableStateListOf<RaneMessage>()
    }

    val conversations = remember {
        mutableStateListOf<RaneConversation>()
    }

    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = RanePurple,
            secondary = RaneCyan,
            background = RaneBackground,
            surface = RaneCard
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = RaneBackground
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "R@NE AI",
                        color = RaneCyan,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Bold
                    )

                    Spacer(
                        modifier = Modifier.weight(1f)
                    )

                    Text(
                        text = avatar.name,
                        color = Color.White,
                        fontSize = 16.sp
                    )
                }

                Spacer(
                    modifier = Modifier.height(6.dp)
                )

                Text(
                    text = status,
                    color = Color.LightGray,
                    fontSize = 12.sp
                )

                Spacer(
                    modifier = Modifier.height(12.dp)
                )

                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement =
                        Arrangement.spacedBy(8.dp)
                ) {
                    items(
                        items = messages,
                        key = { it.id }
                    ) { message ->
                        RaneMessageItem(message)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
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

                    Spacer(
                        modifier = Modifier.width(8.dp)
                    )
Button(
    onClick = {
        val text = inputText.trim()

        if (
            text.isNotEmpty() &&
            !loading &&
            userId.isNotBlank() &&
            conversationId.isNotBlank()
        ) {
            loading = true

            messages.add(
                RaneMessage(
                    role = "user",
                    content = text
                )
            )

            inputText = ""

            scope.launch {
                status = "R@NE AI जवाब तैयार कर रहा है..."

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

                    status = "R@NE AI तैयार है"

                } catch (e: Exception) {
                    status = "जवाब प्राप्त नहीं हुआ: ${
                        e.message ?: "नेटवर्क समस्या"
                    }"
                } finally {
                    loading = false
                }
            }
        } else if (
            userId.isBlank() ||
            conversationId.isBlank()
        ) {
            status = "चैट तैयार हो रही है, कृपया प्रतीक्षा करें।"
        }
    },
    enabled = inputText.isNotBlank() && !loading
) {
    Text("भेजें")
}

                }
            }
        }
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
            messages.add(
                RaneMessage(
                    role = "user",
                    content = text
                )
            )

            inputText = ""

            scope.launch {
                loading = true
                status = "R@NE AI जवाब तैयार कर रहा है..."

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

                    status = "R@NE AI तैयार है"

                } catch (e: Exception) {
                    status = "जवाब प्राप्त नहीं हुआ: ${
                        e.message ?: "नेटवर्क समस्या"
                    }"
                } finally {
                    loading = false
                }
            }
        } else if (userId.isBlank() || conversationId.isBlank()) {
            status = "चैट तैयार हो रही है, कृपया प्रतीक्षा करें।"
        }
    },
    enabled = inputText.isNotBlank() && !loading
) {
    Text("भेजें")
}          
                }
            }
        }
    }
}

@Composable
fun RaneMessageItem(message: RaneMessage) {
    val isUser = message.role == "user"

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) {
            Arrangement.End
        } else {
            Arrangement.Start
        }
    ) {
        Surface(
            color = if (isUser) {
                RanePurple
            } else {
                RaneCard
            },
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.widthIn(max = 300.dp)
        ) {
            Text(
                text = message.content,
                color = Color.White,
                modifier = Modifier.padding(12.dp),
                fontSize = 15.sp
            )
        }
    }
}
private suspend fun requestRaneAI(
    userId: String,
    conversationId: String,
    message: String
): String = withContext(Dispatchers.IO) {

    var connection: HttpURLConnection? = null

    try {
        val url = URL("$RANE_API/chat")

        connection = url.openConnection() as HttpURLConnection

        connection.requestMethod = "POST"
        connection.connectTimeout = 20000
        connection.readTimeout = 60000
        connection.doOutput = true

        connection.setRequestProperty(
            "Content-Type",
            "application/json; charset=UTF-8"
        )

        connection.setRequestProperty(
            "Accept",
            "application/json"
        )

        val request = JSONObject().apply {
            put("userId", userId)
            put("conversationId", conversationId)
            put("message", message)
        }

        connection.outputStream.bufferedWriter(
            Charsets.UTF_8
        ).use { writer ->
            writer.write(request.toString())
            writer.flush()
        }

        val responseCode = connection.responseCode

        val responseText = if (responseCode in 200..299) {
            connection.inputStream.bufferedReader(
                Charsets.UTF_8
            ).use { it.readText() }
        } else {
            connection.errorStream
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
                ?: "सर्वर से संपर्क नहीं हो पाया।"
        }

        if (responseCode !in 200..299) {
            throw Exception(
                "Server Error: $responseCode"
            )
        }

        val json = JSONObject(responseText)

        if (json.optBoolean("success", true).not()) {
            throw Exception(
                json.optString(
                    "error",
                    "AI से जवाब नहीं मिला।"
                )
            )
        }

        val reply = json.optString("reply")
            .ifBlank {
                json.optString("response")
            }
            .ifBlank {
                json.optString("message")
            }

        if (reply.isBlank()) {
            throw Exception(
                "सर्वर का जवाब खाली मिला।"
            )
        }

        reply

    } finally {
        connection?.disconnect()
    }
}
