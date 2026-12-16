package com.example.notes.ui.voice

import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import android.Manifest
import android.speech.SpeechRecognizer
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.platform.LocalView
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.material3.TextButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.AlertDialog
import android.content.pm.ActivityInfo
import android.content.ContextWrapper
import android.content.Context
import android.app.Activity
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.notes.data.local.AuthStore
import com.example.notes.data.remote.ApiClient
import com.example.notes.data.remote.VoiceApiException
import com.example.notes.data.remote.VoiceQuotaResponse
import com.example.notes.ui.i18n.AppLanguage
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.ui.i18n.appStrings
import kotlinx.coroutines.launch
import java.io.File

private const val MAX_RECORDING_MS = 180_000L

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

enum class VoiceInputMode {
    SAVE_AUDIO,
    AI_WRITE
}

private const val VOICE_CONSENT_KEY = "consent_v1"
private const val PRIVACY_URL = "https://notes.raximjonov.uz/privacy.html"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceInputBottomSheet(
    initialMode: VoiceInputMode = VoiceInputMode.AI_WRITE,
    onDismiss: () -> Unit,
    onAudioSaved: (filePath: String, durationMs: Long) -> Unit,
    onAiTextReady: (text: String) -> Unit,
    onSignInClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = appStrings()

    var selectedMode by remember { mutableStateOf(initialMode) }

    // Shown once, before the microphone is first used.
    val consentPrefs = remember(context) { context.getSharedPreferences("voice", Context.MODE_PRIVATE) }
    var hasConsent by remember { mutableStateOf(consentPrefs.getBoolean(VOICE_CONSENT_KEY, false)) }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasMicPermission = granted
    }

    val recorderManager = remember(context) { AudioRecorderManager(context, scope) }
    val recState by recorderManager.state.collectAsStateWithLifecycle()

    var quota by remember { mutableStateOf<VoiceQuotaResponse?>(null) }
    var quotaLoading by remember { mutableStateOf(false) }
    var isSignedIn by remember { mutableStateOf(AuthStore.getActive(context) != null) }

    var isTranscribing by remember { mutableStateOf(false) }
    var transcribeError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        val active = AuthStore.getActive(context)
        isSignedIn = active != null
        if (active != null) {
            quotaLoading = true
            ApiClient.getVoiceQuota().onSuccess { quota = it }
            quotaLoading = false
        }
    }

    // Closing the sheet throws the audio away, so ask first whenever there is some.
    var showDiscardDialog by remember { mutableStateOf(false) }
    // AI writing uses the phone's recogniser; the server is only the fallback.
    val useDeviceSpeech = remember { SpeechRecognizer.isRecognitionAvailable(context) }
    var dictationActive by remember { mutableStateOf(false) }
    var serverText by remember { mutableStateOf<String?>(null) }
    val hasUnsavedAudio = rememberUpdatedState(
        recState.isRecording || recState.recordedFilePath != null || isTranscribing ||
            dictationActive || serverText != null
    )
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { target ->
            val blocked = target == SheetValue.Hidden && hasUnsavedAudio.value
            if (blocked) showDiscardDialog = true
            !blocked
        }
    )

    DisposableEffect(Unit) {
        onDispose {
            recorderManager.cancelAndDiscard()
        }
    }

    // A rotation would recreate the screen and drop the recording.
    val view = LocalView.current
    DisposableEffect(Unit) {
        val activity = context.findActivity()
        val previousOrientation = activity?.requestedOrientation
        activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        onDispose {
            if (previousOrientation != null) activity.requestedOrientation = previousOrientation
        }
    }
    DisposableEffect(recState.isRecording) {
        view.keepScreenOn = recState.isRecording
        onDispose { view.keepScreenOn = false }
    }

    // The microphone goes silent in the background: stop and keep what we have.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP && recorderManager.state.value.isRecording) {
                recorderManager.stopRecording()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(recState.isRecording, recState.elapsedMs >= MAX_RECORDING_MS) {
        if (recState.isRecording && recState.elapsedMs >= MAX_RECORDING_MS) {
            recorderManager.stopRecording()
        }
    }

    // The file is deleted only once its text has arrived; after a failure it
    // stays so the user can retry or save it as audio.
    fun transcribe(path: String, durationMs: Long) {
        isTranscribing = true
        transcribeError = null
        scope.launch {
            val res = ApiClient.transcribeVoice(
                audioFile = File(path),
                durationMs = durationMs,
                appLang = LanguageManager.language.code
            )
            isTranscribing = false
            res.fold(
                onSuccess = { resp ->
                    if (resp.text.isNotBlank()) {
                        recorderManager.cancelAndDiscard()
                        serverText = resp.text
                    } else {
                        transcribeError = "Matn aniqlanmadi, qayta urinib ko'ring"
                    }
                },
                onFailure = { e ->
                    transcribeError = if (e is VoiceApiException && e.errorCode == "quota_exceeded") {
                        s.voiceQuotaExceeded
                    } else {
                        e.message ?: "Xatolik yuz berdi"
                    }
                    ApiClient.getVoiceQuota().onSuccess { quota = it }
                }
            )
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text(s.voiceDiscardTitle) },
            text = { Text(s.voiceDiscardMessage) },
            confirmButton = {
                TextButton(onClick = {
                    showDiscardDialog = false
                    recorderManager.cancelAndDiscard()
                    onDismiss()
                }) { Text(s.voiceDiscardConfirm) }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardDialog = false }) { Text(s.voiceDiscardKeep) }
            }
        )
    }

    if (!hasConsent) {
        val uriHandler = LocalUriHandler.current
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(s.voiceConsentTitle) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(s.voiceConsentMessage)
                    TextButton(onClick = { uriHandler.openUri(PRIVACY_URL) }) {
                        Text(s.voiceConsentPolicy)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    consentPrefs.edit().putBoolean(VOICE_CONSENT_KEY, true).apply()
                    hasConsent = true
                    if (!hasMicPermission) permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                }) { Text(s.voiceConsentAgree) }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text(s.voiceConsentDecline) } }
        )
        return
    }

    ModalBottomSheet(
        onDismissRequest = {
            if (hasUnsavedAudio.value) {
                showDiscardDialog = true
            } else {
                recorderManager.cancelAndDiscard()
                onDismiss()
            }
        },
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header + Token pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = s.voiceSheetTitle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                if (selectedMode == VoiceInputMode.AI_WRITE && isSignedIn && !useDeviceSpeech) {
                    val q = quota
                    if (quotaLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    } else if (q != null && q.is_google_user) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = if (q.tokens_remaining == 0) {
                                MaterialTheme.colorScheme.errorContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AutoAwesome,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp),
                                    tint = if (q.tokens_remaining == 0) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
                                Text(
                                    text = if (q.token_limit < 0) {
                                        s.voiceTokensUnlimited
                                    } else {
                                        s.voiceTokensRemaining(q.tokens_remaining)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (q.tokens_remaining == 0) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // 2-mode segmented switch: "Ovozli saqlash" | "AI yozish"
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    ModeSegmentButton(
                        selected = selectedMode == VoiceInputMode.SAVE_AUDIO,
                        icon = Icons.Filled.GraphicEq,
                        label = s.voiceModeSaveAudio,
                        enabled = !recState.isRecording && !isTranscribing && !dictationActive && serverText == null,
                        onClick = {
                            transcribeError = null
                            selectedMode = VoiceInputMode.SAVE_AUDIO
                        },
                        modifier = Modifier.weight(1f)
                    )
                    ModeSegmentButton(
                        selected = selectedMode == VoiceInputMode.AI_WRITE,
                        icon = Icons.Filled.AutoAwesome,
                        label = s.voiceModeAiWrite,
                        enabled = !recState.isRecording && !isTranscribing && !dictationActive && serverText == null,
                        onClick = {
                            transcribeError = null
                            selectedMode = VoiceInputMode.AI_WRITE
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            // Subtitle + active language indicator for AI mode
            val langLabel = when (LanguageManager.language) {
                AppLanguage.UZ -> "O'zbekcha (Lotin)"
                AppLanguage.RU -> "Русский (Кириллица)"
                AppLanguage.EN -> "English"
            }
            Text(
                text = if (selectedMode == VoiceInputMode.SAVE_AUDIO) {
                    s.voiceSaveSubtitle
                } else {
                    "${s.voiceAiSubtitle} · $langLabel"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Gate checks: Mic permission & Google account for AI mode
            val q = quota
            val aiBlockedNotGoogle = selectedMode == VoiceInputMode.AI_WRITE && !useDeviceSpeech &&
                (!isSignedIn || (q != null && !q.is_google_user))
            val aiBlockedQuotaEmpty = selectedMode == VoiceInputMode.AI_WRITE &&
                q != null && q.is_google_user && q.token_limit == 0 ||
                (selectedMode == VoiceInputMode.AI_WRITE && q != null && q.is_google_user && q.token_limit > 0 && q.tokens_remaining <= 0)

            when {
                hasMicPermission && useDeviceSpeech && selectedMode == VoiceInputMode.AI_WRITE -> {
                    DeviceDictationPanel(
                        languageTag = when (LanguageManager.language) {
                            AppLanguage.UZ -> "uz-UZ"
                            AppLanguage.RU -> "ru-RU"
                            AppLanguage.EN -> "en-US"
                        },
                        maxDurationMs = MAX_RECORDING_MS,
                        onActiveChange = { dictationActive = it },
                        onInsert = { text ->
                            onAiTextReady(text)
                            onDismiss()
                        }
                    )
                }

                serverText != null -> {
                    OutlinedTextField(
                        value = serverText.orEmpty(),
                        onValueChange = { serverText = it },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Button(
                        onClick = {
                            onAiTextReady(serverText.orEmpty().trim())
                            onDismiss()
                        },
                        enabled = !serverText.isNullOrBlank(),
                        modifier = Modifier.fillMaxWidth()
                    ) { Text(s.voiceInsert) }
                }

                !hasMicPermission -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(32.dp)
                            )
                            Text(
                                text = s.voiceMicPermissionNeeded,
                                style = MaterialTheme.typography.bodyMedium,
                                textAlign = TextAlign.Center
                            )
                            Button(onClick = { permissionLauncher.launch(Manifest.permission.RECORD_AUDIO) }) {
                                Text(s.voiceGrantPermission)
                            }
                        }
                    }
                }

                aiBlockedNotGoogle -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = s.voiceGoogleOnlyNotice,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                textAlign = TextAlign.Center
                            )
                            if (onSignInClick != null) {
                                Button(
                                    onClick = {
                                        onDismiss()
                                        onSignInClick()
                                    },
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text(s.continueWithGoogle)
                                }
                            }
                        }
                    }
                }

                aiBlockedQuotaEmpty && !useDeviceSpeech -> {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = s.voiceQuotaExceeded,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(16.dp),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                else -> {
                    // Waveform + Timer Box
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp, horizontal = 16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = "${formatVoiceDuration(recState.elapsedMs)} / ${formatVoiceDuration(MAX_RECORDING_MS)}",
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (recState.isRecording && !recState.isPaused) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )

                            // Live Amplitude Bars
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp),
                                horizontalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                val bars = if (recState.amplitudes.isEmpty()) {
                                    List(28) { 0.12f }
                                } else {
                                    val pad = (28 - recState.amplitudes.size).coerceAtLeast(0)
                                    List(pad) { 0.10f } + recState.amplitudes.takeLast(28)
                                }
                                bars.forEach { level ->
                                    Box(
                                        modifier = Modifier
                                            .width(4.dp)
                                            .height((36.dp * level).coerceAtLeast(4.dp))
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(
                                                if (recState.isRecording && !recState.isPaused) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                                }
                                            )
                                    )
                                }
                            }
                        }
                    }

                    val errMsg = transcribeError ?: recState.error
                    if (!errMsg.isNullOrBlank()) {
                        Text(
                            text = errMsg,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    // Action Buttons
                    when {
                        isTranscribing -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = s.voiceTranscribing,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }

                        recState.isRecording -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (recState.isPaused) recorderManager.resumeRecording()
                                        else recorderManager.pauseRecording()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (recState.isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (recState.isPaused) s.voiceResume else s.voicePause)
                                }

                                Button(
                                    onClick = {
                                        val stopped = recorderManager.stopRecording()
                                        if (stopped != null && selectedMode == VoiceInputMode.AI_WRITE) {
                                            // Automatically start AI transcription upon stop!
                                            transcribe(stopped.first, stopped.second)
                                        }
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.error
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Stop,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(s.voiceStopRecording)
                                }
                            }
                        }

                        recState.recordedFilePath != null -> {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        transcribeError = null
                                        recorderManager.startRecording()
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text(s.voiceRetake)
                                }

                                Button(
                                    onClick = {
                                        val path = recState.recordedFilePath ?: return@Button
                                        val dur = recState.elapsedMs.coerceAtLeast(1000L)
                                        if (selectedMode == VoiceInputMode.SAVE_AUDIO) {
                                            recorderManager.resetState()
                                            onAudioSaved(path, dur)
                                            onDismiss()
                                        } else {
                                            transcribe(path, dur)
                                        }
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (selectedMode == VoiceInputMode.SAVE_AUDIO) Icons.Filled.Check else Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (selectedMode == VoiceInputMode.SAVE_AUDIO) s.voiceSaveToNote
                                        else s.voiceTranscribeWithAi
                                    )
                                }
                            }
                        }

                        else -> {
                            Button(
                                onClick = {
                                    transcribeError = null
                                    recorderManager.startRecording()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(50.dp),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(s.voiceStartRecording, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModeSegmentButton(
    selected: Boolean,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surface.copy(alpha = 0f),
        label = "segment_bg"
    )
    Surface(
        shape = RoundedCornerShape(11.dp),
        color = bg,
        shadowElevation = if (selected) 2.dp else 0.dp,
        modifier = modifier
            .clip(RoundedCornerShape(11.dp))
            .clickable(enabled = enabled, onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}
