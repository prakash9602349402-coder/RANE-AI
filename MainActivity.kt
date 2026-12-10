
package com.rane.ai

import android.os.Bundle
import android.speech.tts.TextToSpeech
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.*
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import java.util.concurrent.Executors
import org.json.JSONArray
import org.json.JSONObject

data class ChatMessage(
    val role: String,
    val text: String
)

class MainActivity : ComponentActivity() {

    private val chatMessages = mutableStateListOf<ChatMessage>()

    private var input by mutableStateOf("")
    private var isSending by mutableStateOf(false)
    private var status by mutableStateOf("R@NE AI तैयार है।")

    private val executor = Executors.newSingleThreadExecutor()

    private var tts: TextToSpeech? = null

    private val apiUrl =
        "https://rane-ai.prakash9602349402.workers.dev/api/chat"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        tts = TextToSpeech(this) { result ->
            if (result == TextToSpeech.SUCCESS) {
                tts?.language = Locale("hi", "IN")
            }
        }

        chatMessages.add(
            ChatMessage(
                "assistant",
                "नमस्कार! मैं R@NE AI हूँ। आपकी क्या सहायता कर सकता हूँ?"
            )
        )

        setContent {
            MaterialTheme {

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp)
                            .imePadding()
                    ) {

                        Text(
                            text = "R@NE AI",
                            fontSize = 30.sp,
                            color = MaterialTheme.colorScheme.primary
                        )

                        Text(
                            text = status,
                            fontSize = 13.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        LazyColumn(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            verticalArrangement =
                                Arrangement.spacedBy(12.dp)
                        ) {

                            items(chatMessages) { message ->

                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalAlignment =
                                        if (message.role == "user")
                                            Alignment.End
                                        else
                                            Alignment.Start
                                ) {

                                    Card(
                                        shape = RoundedCornerShape(12.dp)
                                    ) {

                                        Column(
                                            modifier = Modifier.padding(12.dp)
                                        ) {

                                            Text(
                                                text = if (
                                                    message.role == "user"
                                                ) "आप" else "R@NE AI",
                                                color = MaterialTheme.colorScheme.primary
                                            )

                                            Spacer(
                                                modifier = Modifier.height(5.dp)
                                            )

                                            Text(message.text)

                                            if (message.role == "assistant") {

                                                TextButton(
                                                    onClick = {
                                                        speak(message.text)
                                                    }
                                                ) {
                                                    Text("🔊 जवाब सुनें")
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (isSending) {
                            LinearProgressIndicator(
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text("R@NE AI जवाब तैयार कर रहा है...")
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        OutlinedTextField(
                            value = input,
                            onValueChange = { input = it },
                            modifier = Modifier.fillMaxWidth(),
                            label = { Text("अपना संदेश लिखिए") },
                            enabled = !isSending,
                            maxLines = 4
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        Button(
                            onClick = { sendMessage() },
                            modifier = Modifier.fillMaxWidth(),
                            enabled = !isSending && input.isNotBlank()
                        ) {
                            Text("संदेश भेजें")
                        }
                    }
                }
            }
        }
    }

    private fun sendMessage() {

        val userText = input.trim()

        if (userText.isEmpty() || isSending) return

        input = ""

        chatMessages.add(
            ChatMessage("user", userText)
        )

        isSending = true
        status = "AI से संपर्क हो रहा है..."

        val conversation = chatMessages.takeLast(18).toList()

        executor.execute {

            try {

                val messagesArray = JSONArray()

                messagesArray.put(
                    JSONObject()
                        .put("role", "system")
                        .put(
                            "content",
                            "आप R@NE AI हैं। हमेशा विनम्रता से हिंदी में उत्तर दें।"
                        )
                )

                conversation.forEach { message ->

                    messagesArray.put(
                        JSONObject()
                            .put("role", message.role)
                            .put("content", message.text)
                    )
                }

                val requestBody = JSONObject()
                    .put("messages", messagesArray)
                    .toString()

                val connection =
                    URL(apiUrl).openConnection() as HttpURLConnection

                connection.requestMethod = "POST"
                connection.connectTimeout = 15000
                connection.readTimeout = 60000
                connection.doOutput = true

                connection.setRequestProperty(
                    "Content-Type",
                    "application/json"
                )

                connection.outputStream.use { output ->
                    output.write(requestBody.toByteArray(Charsets.UTF_8))
                }

                val responseCode = connection.responseCode

                val responseText =
                    if (responseCode in 200..299) {
                        connection.inputStream.bufferedReader().use {
                            it.readText()
                        }
                    } else {
                        connection.errorStream?.bufferedReader()?.use {
                            it.readText()
                        } ?: ""
                    }

                connection.disconnect()

                val result = JSONObject(responseText)

                if (responseCode !in 200..299 ||
                    !result.optBoolean("success", false)
                ) {
                    throw Exception(
                        result.optString(
                            "error",
                            "AI सेवा से जवाब नहीं मिला।"
                        )
                    )
                }

                val answer = result.optString("reply").trim()

                if (answer.isEmpty()) {
                    throw Exception("AI से खाली जवाब मिला।")
                }

                runOnUiThread {

                    chatMessages.add(
                        ChatMessage("assistant", answer)
                    )

                    status = "R@NE AI सक्रिय है।"
                }

            } catch (error: Exception) {

                runOnUiThread {

                    chatMessages.add(
                        ChatMessage(
                            "assistant",
                            "क्षमा कीजिए, समस्या आई: ${error.message}"
                        )
                    )

                    status = "कनेक्शन में समस्या।"
                }

            } finally {

                runOnUiThread {
                    isSending = false
                }
            }
        }
    }

    private fun speak(message: String) {

        tts?.speak(
            message,
            TextToSpeech.QUEUE_FLUSH,
            null,
            "rane-ai-response"
        )
    }

    override fun onDestroy() {
        tts?.shutdown()
        executor.shutdown()
        super.onDestroy()
    }
}
