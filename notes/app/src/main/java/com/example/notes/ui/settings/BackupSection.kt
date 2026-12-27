package com.example.notes.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.notes.NotesApplication
import com.example.notes.backup.BackupManager
import com.example.notes.backup.BackupManager.State
import com.example.notes.ui.i18n.BackupStrings
import com.example.notes.ui.i18n.appStrings
import com.example.notes.ui.lock.PinDialog

/** Opens the system's file screens and shows how it went. [rows] draws the two buttons. */
@Composable
internal fun BackupSection(rows: @Composable (working: Boolean, onSave: () -> Unit, onRestore: () -> Unit) -> Unit) {
    val s = appStrings().actions.backup
    val context = LocalContext.current
    val app = context.applicationContext as NotesApplication
    val state by BackupManager.state.collectAsStateWithLifecycle()

    val save = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")) { uri ->
        if (uri != null) BackupManager.save(app, uri)
    }
    val restore = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) BackupManager.restore(app, uri)
    }
    val lockedCount by app.repository.lockedCount.collectAsStateWithLifecycle(initialValue = 0)
    var askPin by remember { mutableStateOf(false) }
    // A phone without the system file screen throws instead of opening it.
    fun openOrFail(open: () -> Unit) = runCatching(open).onFailure {
        android.widget.Toast.makeText(context, app.genericError(), android.widget.Toast.LENGTH_LONG).show()
    }

    fun startSaving() = openOrFail { save.launch(BackupManager.suggestFileName()) }

    if (askPin) {
        PinDialog(
            userId = app.repository.activeUserId(),
            onCancel = { askPin = false },
            onDone = {
                askPin = false
                startSaving()
            }
        )
    }

    rows(
        state == State.Working,
        {
            // The file has the locked notes too, as plain text.
            if (lockedCount > 0) askPin = true else startSaving()
        },
        // Messengers and cloud drives often forget the zip type of a file.
        { openOrFail { restore.launch(arrayOf("*/*")) } }
    )

    resultText(state, s)?.let { text ->
        AlertDialog(
            onDismissRequest = { BackupManager.dismiss() },
            title = { Text(s.title) },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = { BackupManager.dismiss() }) { Text(s.ok) } }
        )
    }
}

private fun NotesApplication.genericError() =
    com.example.notes.ui.i18n.LanguageManager.currentStrings(this).actions.genericError

internal fun resultText(state: State, s: BackupStrings): String? = when (state) {
    State.Idle, State.Working -> null
    is State.Saved -> listOfNotNull(
        s.saved(state.result.notes),
        state.result.missingMedia.takeIf { it > 0 }?.let(s.missingMedia),
        s.savedPrivacy
    ).joinToString("\n\n")
    is State.Restored -> listOfNotNull(
        state.result.added.let { if (it > 0) s.restored(it) else s.nothingNew },
        state.result.alreadyHere.takeIf { it > 0 }?.let(s.alreadyHere),
        state.result.missingMedia.takeIf { it > 0 }?.let(s.missingMedia)
    ).joinToString("\n\n")
    State.NothingToSave -> s.nothingToSave
    State.SaveFailed -> s.saveFailed
    State.RestoreFailed -> s.restoreFailed
    State.NotABackup -> s.notABackup
    State.NewerBackup -> s.newerBackup
}
