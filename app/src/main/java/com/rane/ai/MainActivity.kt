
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

