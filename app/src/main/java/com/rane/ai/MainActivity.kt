package com.rane.ai

import android.Manifest
import android.content.Intent
import android.content.Context
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.net.Uri
import android.media.AudioManager
import android.media.ToneGenerator
import android.media.AudioTrack
import android.media.AudioAttributes
import android.media.AudioFormat
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.exp
import kotlin.math.cos
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.*
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.*
import androidx.compose.ui.unit.*
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.core.content.ContextCompat
import kotlinx.coroutines.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import android.provider.OpenableColumns
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import java.text.SimpleDateFormat
import java.util.Date
import java.util.UUID
private const val RANE_API =
    "https://rane-ai.prakash9602349402.workers.dev/api"

private val RaneBackground = Color(0xFF10131C)
private val RaneCard = Color(0xFF1B2030)
private val RanePurple = Color(0xFF6745AC)
private val RaneCyan = Color(0xFF35D6E8)

data class RaneMessage(
    val role: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis()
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
    val secondaryColor: Color = RanePurple,
    val height: Float = 220f,
    val speed: Float = 1f,
    val intensity: Float = 1f,
    val enabled: Boolean = true
)
data class RaneConversation(
    val id: String,
    val title: String,
    val updatedAt: Long = System.currentTimeMillis()
)

enum class RaneScreen {
    CHAT,
    AVATAR_STUDIO,
    WAVE_STUDIO,
    HISTORY_STUDIO,
    GESTURE_STUDIO,
    SOUND_STUDIO
}
/** User-configurable sound controls for the adaptive R@NE AI sound engine. */
data class RaneSoundSettings(
    val masterEnabled: Boolean = true,
    val volume: Float = 0.35f,
    val typingEnabled: Boolean = true,
    val searchEnabled: Boolean = true,
    val processingEnabled: Boolean = true,
    val readyEnabled: Boolean = true,
    val errorEnabled: Boolean = true,
    val touchEnabled: Boolean = true,
    val ambientEnabled: Boolean = false
)

enum class RaneSoundType {
    TYPING, SEARCH, PROCESSING, READY, ERROR, TOUCH
}

/** Procedural audio: no extra audio files or downloads are required. */
object RaneSoundEngine {
    private const val SAMPLE_RATE = 22050
    private var activeTrack: AudioTrack? = null
    private var ambientTrack: AudioTrack? = null
    @Volatile private var generation = 0

    private fun enabled(type: RaneSoundType, settings: RaneSoundSettings): Boolean = when (type) {
        RaneSoundType.TYPING -> settings.typingEnabled
        RaneSoundType.SEARCH -> settings.searchEnabled
        RaneSoundType.PROCESSING -> settings.processingEnabled
        RaneSoundType.READY -> settings.readyEnabled
        RaneSoundType.ERROR -> settings.errorEnabled
        RaneSoundType.TOUCH -> settings.touchEnabled
    }

    @Synchronized
    fun play(
        context: Context,
        type: RaneSoundType,
        settings: RaneSoundSettings,
        speaking: Boolean = false
    ) {
        if (!settings.masterEnabled || !enabled(type, settings) || speaking) return
        generation += 1
        val currentGeneration = generation
        activeTrack?.let { old ->
            runCatching { old.stop() }
            runCatching { old.release() }
        }
        activeTrack = null
        val samples = createEffect(type)
        val track = createTrack(samples.size * 2)
        if (track == null) return
        track.setVolume(settings.volume.coerceIn(0f, 1f))
        activeTrack = track
        Thread {
            try {
                track.write(samples, 0, samples.size)
                if (currentGeneration == generation) {
                    track.play()
                    Thread.sleep((samples.size * 1000L / SAMPLE_RATE) + 80L)
                }
            } catch (_: Exception) {
            } finally {
                synchronized(this) {
                    if (activeTrack === track) activeTrack = null
                }
                runCatching { track.release() }
            }
        }.apply { name = "RaneSound-${type.name}"; isDaemon = true; start() }
    }

    @Synchronized
    fun startAmbient(context: Context, settings: RaneSoundSettings) {
        if (!settings.masterEnabled || !settings.ambientEnabled || ambientTrack != null) return
        val samples = createAmbient()
        val track = createTrack(samples.size * 2) ?: return
        try {
            track.setVolume((settings.volume * 0.22f).coerceIn(0f, 0.22f))
            track.write(samples, 0, samples.size)
            track.setLoopPoints(0, samples.size, -1)
            track.play()
            ambientTrack = track
        } catch (_: Exception) {
            runCatching { track.release() }
        }
    }

    @Synchronized
    fun stopAmbient() {
        ambientTrack?.let { track ->
            runCatching { track.pause() }
            runCatching { track.flush() }
            runCatching { track.stop() }
            runCatching { track.release() }
        }
        ambientTrack = null
    }

