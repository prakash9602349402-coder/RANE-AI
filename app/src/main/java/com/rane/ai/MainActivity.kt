
package com.rane.ai

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

@Composable
private fun RaneAIApp() {
    var currentScreen by remember {
        mutableStateOf(RaneScreen.WELCOME)
    }

    MaterialTheme {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = Color(0xFFFFF8FE)
        ) {
            when (currentScreen) {
                RaneScreen.WELCOME -> WelcomeScreen {
                    currentScreen = RaneScreen.HOME
                }

                RaneScreen.HOME -> DashboardScreen(
                    onChat = { currentScreen = RaneScreen.CHAT },
                    onVoice = { currentScreen = RaneScreen.VOICE },
                    onSettings = { currentScreen = RaneScreen.SETTINGS }
                )

                RaneScreen.CHAT -> FeatureScreen(
                    title = "AI Chat",
                    description = "यहाँ AI से बातचीत करने की सुविधा जोड़ी जाएगी।",
                    onBack = { currentScreen = RaneScreen.HOME }
                )

                RaneScreen.VOICE -> FeatureScreen(
                    title = "Voice Assistant",
                    description = "यहाँ आवाज पहचानने और बोलकर जवाब देने की सुविधा जोड़ी जाएगी।",
                    onBack = { currentScreen = RaneScreen.HOME }
                )

                RaneScreen.SETTINGS -> FeatureScreen(
                    title = "Settings",
                    description = "यहाँ R@NE AI की सेटिंग और नियंत्रण मिलेंगे।",
                    onBack = { currentScreen = RaneScreen.HOME }
                )
            }
        }
    }
}

@Composable
private fun WelcomeScreen(onStart: () -> Unit) {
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
            fontWeight = FontWeight.Bold,
            color = Color(0xFF211D29)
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
                containerColor = Color(0xFF6745AC)
            )
        ) {
            Text(
                text = "शुरू करें",
                fontSize = 18.sp,
                modifier = Modifier.padding(
                    horizontal = 18.dp,
                    vertical = 6.dp
                )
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
            color = Color(0xFF6745AC)
        )

        Text(
            text = "आपका व्यक्तिगत AI सहायक",
            fontSize = 17.sp,
            color = Color.DarkGray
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
            .clickable { onClick() },
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = Color.White
        ),
        elevation = CardDefaults.cardElevation(
            defaultElevation = 3.dp
        )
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

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = description,
                    fontSize = 14.sp,
                    color = Color.Gray
                )
            }

            Text(
                text = "›",
                fontSize = 30.sp,
                color = Color(0xFF6745AC)
            )
        }
    }
}

@Composable
private fun FeatureScreen(
    title: String,
    description: String,
    onBack: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = title,
            fontSize = 30.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF6745AC)
        )

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = description,
            fontSize = 17.sp,
            lineHeight = 26.sp
        )

        Spacer(modifier = Modifier.height(36.dp))

        Button(onClick = onBack) {
            Text("वापस Dashboard पर जाएँ")
        }
    }
}

