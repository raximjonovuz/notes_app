package com.example.notes.ui.voice

import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.TextButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.notes.ui.i18n.appStrings
import com.example.notes.util.Logger
import kotlinx.coroutines.delay

private fun Context.isOnline(): Boolean {
    val manager = getSystemService(ConnectivityManager::class.java) ?: return true
    val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
    return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
}

private const val RESTART_MS = 250L
private const val RETRY_MS = 600L
private const val MAX_ERRORS_IN_ROW = 4
private const val MAX_SILENT_ROUNDS = 6

/**
 * Keeps the phone's speech recogniser listening until the user stops it.
 * Android ends a session at every pause, so each result is appended and a new
 * session is started. All calls happen on the main thread.
 */
private class DeviceDictation(private val context: Context, private val languageTag: String) {
    var listening by mutableStateOf(false)
        private set
    var text by mutableStateOf("")
    var partial by mutableStateOf("")
        private set
    var level by mutableStateOf(0f)
        private set
    var failed by mutableStateOf(false)
        private set

    private var recognizer: SpeechRecognizer? = null
    private val handler = Handler(Looper.getMainLooper())
    private var silentRounds = 0
    private var errorsInRow = 0

    var offline by mutableStateOf(false)
        private set

    fun start() {
        offline = !context.isOnline()
        if (offline) return
        failed = false
        listening = true
        silentRounds = 0
        errorsInRow = 0
        listen()
    }

    /** Stops at once and keeps exactly what is on screen. */
    fun stop() {
        if (!listening) return
        listening = false
        append(partial)
        release()
    }

    fun clear() {
        stop()
        text = ""
        partial = ""
        failed = false
    }

    fun release() {
        handler.removeCallbacksAndMessages(null)
        runCatching { recognizer?.destroy() }
        recognizer = null
        level = 0f
    }

    private fun append(piece: String) {
        if (piece.isNotBlank()) text = if (text.isBlank()) piece.trim() else "${text.trimEnd()} ${piece.trim()}"
        partial = ""
    }

    private fun listen() {
        if (!listening) return
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, languageTag)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, languageTag)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, false)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
            .putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 4000L)
        val active = recognizer ?: SpeechRecognizer.createSpeechRecognizer(context)
            .also {
                it.setRecognitionListener(listener)
                recognizer = it
            }
        active.startListening(intent)
    }

    private fun restartSoon(delayMs: Long) {
        handler.postDelayed({ listen() }, delayMs)
    }

    private val listener = object : RecognitionListener {
        override fun onResults(results: Bundle?) {
            if (!listening) return
            append(results.first() ?: partial)
            silentRounds = 0
            errorsInRow = 0
            restartSoon(RESTART_MS)
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (!listening) return
            partialResults.first()?.let {
                partial = it
                silentRounds = 0
                errorsInRow = 0
            }
        }

        override fun onError(error: Int) {
            if (!listening) return
            Logger.w("DeviceDictation", "recognizer error $error")
            append(partial)
            if (!context.isOnline()) {
                offline = true
                listening = false
                release()
                return
            }
            // A pause ends a session with one of these; keep listening through it.
            val silence = error == SpeechRecognizer.ERROR_NO_MATCH ||
                error == SpeechRecognizer.ERROR_SPEECH_TIMEOUT
            if (silence) silentRounds++ else errorsInRow++
            when {
                error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ||
                    errorsInRow > MAX_ERRORS_IN_ROW -> giveUp()
                silentRounds > MAX_SILENT_ROUNDS -> stop()
                // Samsung and others report "busy" or "client" when restarted too fast.
                silence -> restartSoon(RESTART_MS)
                else -> {
                    release()
                    restartSoon(RETRY_MS * errorsInRow)
                }
            }
        }

        /** Red message only when nothing at all was recognised. */
        private fun giveUp() {
            listening = false
            failed = text.isBlank()
            release()
        }

        override fun onRmsChanged(rmsdB: Float) {
            level = (rmsdB / 10f).coerceIn(0f, 1f)
        }

        override fun onReadyForSpeech(params: Bundle?) = Unit
        override fun onBeginningOfSpeech() = Unit
        override fun onBufferReceived(buffer: ByteArray?) = Unit
        override fun onEndOfSpeech() = Unit
        override fun onEvent(eventType: Int, params: Bundle?) = Unit

        private fun Bundle?.first(): String? =
            this?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.takeIf { it.isNotBlank() }
    }
}

/**
 * Live dictation: the text appears above the timer while the user speaks, can
 * be corrected after stopping, and reaches the note only via "add".
 *
 * [onActiveChange] tells the sheet there is something that closing would lose.
 */
@Composable
fun DeviceDictationPanel(
    languageTag: String,
    maxDurationMs: Long,
    onActiveChange: (Boolean) -> Unit,
    onInsert: (String) -> Unit,
    insertLabel: String? = null,
    /** Non-null switches to the large one-button look, with this as the example to say. */
    heroHint: String? = null
) {
    val context = LocalContext.current
    val s = appStrings()
    val dictation = remember(languageTag) { DeviceDictation(context.applicationContext, languageTag) }
    var elapsedMs by remember { mutableStateOf(0L) }

    val listening = dictation.listening
    val shownText = listOf(dictation.text, dictation.partial).filter { it.isNotBlank() }.joinToString(" ")
    val hasText = shownText.isNotBlank()

    LaunchedEffect(listening || hasText) { onActiveChange(listening || hasText) }
    LaunchedEffect(listening) {
        while (dictation.listening) {
            delay(200)
            elapsedMs += 200
            if (elapsedMs >= maxDurationMs) dictation.stop()
        }
    }

    val view = LocalView.current
    DisposableEffect(listening) {
        view.keepScreenOn = listening
        onDispose { view.keepScreenOn = false }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, dictation) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) dictation.stop()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            dictation.release()
            onActiveChange(false)
        }
    }

    if (heroHint != null) {
        HeroDictation(
            dictation = dictation,
            hint = heroHint,
            insertLabel = insertLabel ?: s.voiceInsert,
            onStart = {
                elapsedMs = 0L
                dictation.start()
            },
            onClear = {
                dictation.clear()
                elapsedMs = 0L
            },
            onInsert = onInsert
        )
        return
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Text on top: live while listening, editable afterwards.
        if (!listening && hasText) {
            OutlinedTextField(
                value = dictation.text,
                onValueChange = { dictation.text = it },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = 240.dp)
            )
        } else {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                modifier = Modifier.fillMaxWidth()
            ) {
                val scroll = rememberScrollState()
                LaunchedEffect(shownText) { scroll.animateScrollTo(scroll.maxValue) }
                Text(
                    text = shownText.ifBlank { s.voiceSpeakNow },
                    style = MaterialTheme.typography.bodyLarge,
                    color = if (hasText) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .heightIn(min = 120.dp, max = 240.dp)
                        .verticalScroll(scroll)
                        .padding(16.dp)
                )
            }
        }

        if (dictation.offline || dictation.failed) {
            Text(
                text = if (dictation.offline) s.voiceOnlineOnly else s.voiceRecognizeError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error
            )
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(36.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${formatVoiceDuration(elapsedMs)} / ${formatVoiceDuration(maxDurationMs)}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.width(8.dp))
            listOf(0.5f, 0.8f, 1f, 0.8f, 0.5f).forEach { weight ->
                val barHeight by animateDpAsState(
                    targetValue = if (listening) 6.dp + 28.dp * (dictation.level * weight) else 6.dp,
                    label = "voice_level"
                )
                Box(
                    Modifier
                        .width(5.dp)
                        .height(barHeight)
                        .background(MaterialTheme.colorScheme.primary, RoundedCornerShape(3.dp))
                )
            }
        }

        val buttonShape = RoundedCornerShape(14.dp)
        val buttonModifier = Modifier.height(50.dp)
        when {
            listening -> Button(
                onClick = { dictation.stop() },
                shape = buttonShape,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                modifier = buttonModifier.fillMaxWidth()
            ) { ButtonLabel(Icons.Filled.Stop, s.voiceStopRecording) }

            hasText -> {
                Button(
                    onClick = { onInsert(dictation.text.trim()) },
                    enabled = dictation.text.isNotBlank(),
                    shape = buttonShape,
                    modifier = buttonModifier.fillMaxWidth()
                ) { ButtonLabel(Icons.Filled.Check, insertLabel ?: s.voiceInsert) }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = {
                            dictation.clear()
                            elapsedMs = 0L
                        },
                        shape = buttonShape,
                        modifier = buttonModifier.weight(1f)
                    ) { ButtonLabel(Icons.Filled.Refresh, s.voiceRetake) }
                    OutlinedButton(
                        onClick = { dictation.start() },
                        enabled = elapsedMs < maxDurationMs,
                        shape = buttonShape,
                        modifier = buttonModifier.weight(1f)
                    ) { ButtonLabel(Icons.Filled.Mic, s.voiceResume) }
                }
            }

            else -> Button(
                onClick = {
                    elapsedMs = 0L
                    dictation.start()
                },
                shape = buttonShape,
                modifier = buttonModifier.fillMaxWidth()
            ) { ButtonLabel(Icons.Filled.Mic, s.voiceStartRecording) }
        }
    }
}

/** One large microphone; after stopping, the heard text and one button. */
@Composable
private fun HeroDictation(
    dictation: DeviceDictation,
    hint: String,
    insertLabel: String,
    onStart: () -> Unit,
    onClear: () -> Unit,
    onInsert: (String) -> Unit
) {
    val s = appStrings()
    val r = s.reminders
    val listening = dictation.listening
    val shownText = listOf(dictation.text, dictation.partial).filter { it.isNotBlank() }.joinToString(" ")
    val heard = !listening && shownText.isNotBlank()

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (heard) {
            OutlinedTextField(
                value = dictation.text,
                onValueChange = { dictation.text = it },
                textStyle = MaterialTheme.typography.titleLarge,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 96.dp, max = 200.dp)
            )
        } else {
            val scroll = rememberScrollState()
            LaunchedEffect(shownText) { scroll.animateScrollTo(scroll.maxValue) }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 72.dp, max = 160.dp)
                    .verticalScroll(scroll),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (listening) shownText.ifBlank { r.listening } else hint,
                    style = if (listening) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                    color = if (shownText.isNotBlank()) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center
                )
            }
        }

        if (!heard) {
            Box(modifier = Modifier.size(128.dp), contentAlignment = Alignment.Center) {
                if (listening) {
                    // Grows with the voice, so it is visible that the phone hears.
                    val halo by animateDpAsState(96.dp + 32.dp * dictation.level, label = "voice_halo")
                    Box(Modifier.size(halo).background(MaterialTheme.colorScheme.errorContainer, CircleShape))
                }
                FilledIconButton(
                    onClick = { if (listening) dictation.stop() else onStart() },
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (listening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        contentColor = if (listening) MaterialTheme.colorScheme.onError else MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.size(96.dp)
                ) {
                    Icon(
                        if (listening) Icons.Filled.Stop else Icons.Filled.Mic,
                        contentDescription = if (listening) s.voiceStopRecording else s.voiceStartRecording,
                        modifier = Modifier.size(44.dp)
                    )
                }
            }
            Text(if (listening) r.speakDone else r.tapToSpeak, style = MaterialTheme.typography.titleMedium)
        }

        if (dictation.offline || dictation.failed) {
            Text(
                text = if (dictation.offline) s.voiceOnlineOnly else s.voiceRecognizeError,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        }

        if (heard) {
            Button(
                onClick = { onInsert(dictation.text.trim()) },
                enabled = dictation.text.isNotBlank(),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
            ) { ButtonLabel(Icons.Filled.Check, insertLabel) }
            TextButton(onClick = onClear, modifier = Modifier.heightIn(min = 48.dp)) {
                ButtonLabel(Icons.Filled.Refresh, s.voiceRetake)
            }
        }
    }
}

@Composable
private fun ButtonLabel(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String) {
    Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
    Spacer(Modifier.width(6.dp))
    Text(label, fontWeight = FontWeight.SemiBold, maxLines = 1)
}
