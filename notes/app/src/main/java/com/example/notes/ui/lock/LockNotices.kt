package com.example.notes.ui.lock

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.notes.data.local.NotePin
import com.example.notes.data.repository.NoteRepository
import com.example.notes.ui.i18n.appStrings
import kotlinx.coroutines.launch

/** Tells the owner that somebody is replacing the PIN or has replaced it. Null when there is nothing to tell. */
@Composable
fun pinResetNotice(userId: Int): (@Composable (Modifier) -> Unit)? {
    val context = LocalContext.current
    val s = appStrings().actions.lock
    val changes by NotePin.changes.collectAsState()
    var askPin by remember { mutableStateOf(false) }
    val running = remember(changes, userId) {
        NotePin.isSet(context, userId) && NotePin.resetLeftMs(context, userId) != null
    }
    val unseen = remember(changes, userId) { NotePin.hasUnseenReset(context, userId) }
    if (askPin) PinDialog(userId, onCancel = { askPin = false }, onDone = { askPin = false })
    if (!running && !unseen) return null
    return { modifier ->
        Surface(
            onClick = { if (running) askPin = true else NotePin.markResetSeen(context, userId) },
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            shadowElevation = 4.dp,
            modifier = modifier
        ) {
            Text(
                text = if (running) s.resetRunning else s.resetDone,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
            )
        }
    }
}

/** Not asked again until the next start of the app. */
private var laterChosen = false

/** After signing in: the notes locked as a guest go into the account only with their PIN. */
@Composable
fun LockedGuestNotes(repository: NoteRepository) {
    val s = appStrings()
    val scope = rememberCoroutineScope()
    val count by repository.lockedGuestNotes.collectAsStateWithLifecycle(initialValue = 0)
    var later by remember { mutableStateOf(laterChosen) }
    var askPin by remember { mutableStateOf(false) }
    if (count == 0) return
    if (askPin) {
        PinDialog(
            userId = 0,
            title = s.actions.lock.guestNotesTitle,
            onCancel = { askPin = false },
            onDone = { scope.launch { repository.moveLockedGuestNotes() } }
        )
    } else if (!later) {
        fun close() {
            laterChosen = true
            later = true
        }
        AlertDialog(
            onDismissRequest = ::close,
            title = { Text(s.actions.lock.guestNotesTitle) },
            text = { Text(s.actions.lock.guestNotesText) },
            confirmButton = { Button(onClick = { askPin = true }) { Text(s.actions.lock.next) } },
            dismissButton = { TextButton(onClick = ::close) { Text(s.signInOfferLater) } }
        )
    }
}
