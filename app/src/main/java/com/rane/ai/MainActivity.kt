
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
