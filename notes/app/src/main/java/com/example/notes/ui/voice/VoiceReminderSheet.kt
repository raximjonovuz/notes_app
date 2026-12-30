package com.example.notes.ui.voice

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.notes.alarm.NoteAlarmScheduler
import com.example.notes.ui.components.ReminderPickerSheet
import com.example.notes.ui.components.formatReminderLabel
import com.example.notes.ui.i18n.AppLanguage
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.ui.i18n.appStrings
import com.example.notes.util.ReminderParser

private const val MAX_SENTENCE_MS = 60_000L
private const val MAX_TITLE_LENGTH = 100

/**
 * "Remind me": one sentence is spoken (or typed), its time is found on the
 * phone, and nothing is saved until the user has seen that time.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VoiceReminderSheet(
    onDismiss: () -> Unit,
    onSave: (title: String, sentence: String, reminderAt: Long, repeat: String, alertMode: String) -> Unit
) {
    val context = LocalContext.current
    val s = appStrings()
    val r = s.reminders

    // The same consent as for dictation in a note.
    val consentPrefs = remember(context) { context.getSharedPreferences("voice", Context.MODE_PRIVATE) }
    var hasConsent by remember { mutableStateOf(consentPrefs.getBoolean(VOICE_CONSENT_KEY, false)) }
    var hasMicPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    val permissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        hasMicPermission = it
    }
    val canDictate = remember { SpeechRecognizer.isRecognitionAvailable(context) }

    var sentence by rememberSaveable { mutableStateOf("") }
    var typed by rememberSaveable { mutableStateOf("") }
    var title by rememberSaveable { mutableStateOf("") }
    var reminderAt by rememberSaveable { mutableStateOf<Long?>(null) }
    var otherAt by rememberSaveable { mutableStateOf<Long?>(null) }
    var note by rememberSaveable { mutableStateOf<String?>(null) }
    var alertMode by rememberSaveable { mutableStateOf(NoteAlarmScheduler.ALERT_ALARM) }
    var repeat by rememberSaveable { mutableStateOf(NoteAlarmScheduler.REPEAT_NONE) }
    var showPicker by remember { mutableStateOf(false) }
    var typing by rememberSaveable { mutableStateOf(false) }
    var voiceActive by remember { mutableStateOf(false) }

    fun understand(text: String) {
        val parsed = ReminderParser.parse(text, System.currentTimeMillis())
        sentence = text.trim()
        title = parsed.task.ifBlank { sentence }.take(MAX_TITLE_LENGTH)
        reminderAt = parsed.at
        otherAt = parsed.other
        repeat = parsed.repeat
        note = when {
            parsed.at == null -> r.noTime
            parsed.movedToTomorrow -> r.movedToTomorrow
            parsed.assumedHour -> r.assumedHour
            else -> null
        }
    }

    if (!hasConsent && canDictate) {
        val uriHandler = LocalUriHandler.current
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(s.voiceConsentTitle) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(s.voiceConsentMessage)
                    TextButton(onClick = { uriHandler.openUri(PRIVACY_URL) }) { Text(s.voiceConsentPolicy) }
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
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (sentence.isEmpty()) {
                Text(
                    r.voicePrompt,
                    style = MaterialTheme.typography.headlineSmall,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                if (canDictate && !typing) {
                    if (hasMicPermission) {
                        DeviceDictationPanel(
                            languageTag = when (LanguageManager.language) {
                                AppLanguage.UZ -> "uz-UZ"
                                AppLanguage.RU -> "ru-RU"
                                AppLanguage.EN -> "en-US"
                            },
                            maxDurationMs = MAX_SENTENCE_MS,
                            onActiveChange = { voiceActive = it },
                            onInsert = ::understand,
                            insertLabel = r.next,
                            heroHint = r.voiceExample
                        )
                    } else {
                        Text(s.voiceMicPermissionNeeded, style = MaterialTheme.typography.bodyLarge)
                        PrimaryButton(Icons.Filled.Mic, s.voiceGrantPermission) {
                            permissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                        }
                    }
                    if (!voiceActive) {
                        LinkButton(Icons.Filled.Keyboard, r.typeInstead, Modifier.align(Alignment.CenterHorizontally)) {
                            typing = true
                        }
                    }
                } else {
                    // For a noisy place, or a phone that does not hear the language well.
                    Text(
                        r.voiceExample,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = typed,
                        onValueChange = { typed = it },
                        label = { Text(r.typeSentence) },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth()
                    )
                    PrimaryButton(Icons.Filled.Check, r.next, enabled = typed.isNotBlank()) { understand(typed) }
                    if (canDictate) {
                        LinkButton(Icons.Filled.Mic, r.speakInstead, Modifier.align(Alignment.CenterHorizontally)) {
                            typing = false
                        }
                    }
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        r.voiceReminder,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    LinkButton(Icons.Filled.Refresh, s.voiceRetake) {
                        sentence = ""
                        typed = ""
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(MAX_TITLE_LENGTH) },
                    textStyle = MaterialTheme.typography.titleMedium,
                    shape = RoundedCornerShape(16.dp),
                    trailingIcon = { Icon(Icons.Filled.Edit, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth()
                )
                val at = reminderAt
                if (at != null) TimeCard(formatReminderLabel(at, r), r.change) { showPicker = true }
                val repeatText = when {
                    repeat == NoteAlarmScheduler.REPEAT_DAILY -> r.daily
                    repeat == NoteAlarmScheduler.REPEAT_WEEKLY -> r.weekly
                    NoteAlarmScheduler.isMonthly(repeat) -> r.monthly
                    else -> null
                }
                if (repeatText != null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Repeat, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("${r.repeat}: $repeatText", style = MaterialTheme.typography.titleSmall)
                    }
                }
                val warning = note ?: if (at == null) r.noTime else null
                if (warning != null) WarningCard(if (at == null) Icons.Filled.Schedule else Icons.Filled.Info, warning)
                otherAt?.let { other ->
                    OutlinedButton(
                        onClick = {
                            otherAt = reminderAt
                            reminderAt = other
                            note = null
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("${r.orAt}: ${formatReminderLabel(other, r)}?")
                    }
                }
                if (at == null) {
                    PrimaryButton(Icons.Filled.Schedule, r.chooseTime) { showPicker = true }
                } else {
                    AlertModeSwitch(alertMode, r.alarm, r.notification) { alertMode = it }
                    PrimaryButton(Icons.Filled.Check, s.save) {
                        // The card may have stayed open past the time it shows.
                        if (at <= System.currentTimeMillis()) {
                            showPicker = true
                        } else {
                            onSave(title.trim().ifEmpty { sentence.take(MAX_TITLE_LENGTH) }, sentence, at, repeat, alertMode)
                        }
                    }
                }
            }
        }
    }

    if (showPicker) {
        ReminderPickerSheet(
            initialReminderAt = reminderAt,
            initialRepeat = repeat,
            initialAlertMode = alertMode,
            onDismiss = { showPicker = false },
            onSave = { picked, pickedRepeat, mode ->
                reminderAt = picked
                repeat = pickedRepeat
                alertMode = mode
                otherAt = null
                note = null
                showPicker = false
            },
            onRemove = {
                reminderAt = null
                showPicker = false
            }
        )
    }
}

@Composable
private fun PrimaryButton(icon: ImageVector, label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
    ) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text(label, style = MaterialTheme.typography.titleMedium)
    }
}

@Composable
private fun LinkButton(icon: ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TextButton(onClick = onClick, modifier = modifier.heightIn(min = 48.dp)) {
        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(6.dp))
        Text(label)
    }
}

/** The found time, large, and plainly something that can be tapped to change. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeCard(label: String, changeLabel: String, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(Icons.Filled.Schedule, contentDescription = null, modifier = Modifier.size(32.dp))
            Column(modifier = Modifier.weight(1f)) {
                // "Today, 13:50": the day above, the time large.
                Text(label.substringBeforeLast(", "), style = MaterialTheme.typography.titleMedium)
                Text(
                    label.substringAfterLast(", "),
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(20.dp))
                Text(changeLabel, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

@Composable
private fun WarningCard(icon: ImageVector, text: String) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(20.dp))
            Text(text, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlertModeSwitch(selected: String, alarm: String, notification: String, onSelect: (String) -> Unit) {
    val options = listOf(
        Triple(NoteAlarmScheduler.ALERT_ALARM, alarm, Icons.Filled.Alarm),
        Triple(NoteAlarmScheduler.ALERT_SOUND, notification, Icons.Filled.Notifications)
    )
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, (mode, label, icon) ->
            SegmentedButton(
                selected = selected == mode,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, options.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    activeContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    activeBorderColor = MaterialTheme.colorScheme.primary
                ),
                icon = {
                    SegmentedButtonDefaults.Icon(selected == mode) {
                        Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                },
                label = { Text(label, maxLines = 1) },
                modifier = Modifier.heightIn(min = 56.dp)
            )
        }
    }
}
