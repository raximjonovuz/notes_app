package com.example.notes.share

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.example.notes.MainActivity
import com.example.notes.NotesApplication
import com.example.notes.alarm.NoteAlarmScheduler
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.util.Logger
import com.example.notes.util.SyncTrigger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/**
 * "Share" from another app. Has no screen of its own: the note is saved
 * first, then the app opens on it like it does from a reminder.
 */
class ShareActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = applicationContext as NotesApplication
        val shared = runCatching { SharedNoteImporter.read(intent) }.getOrNull()
        if (shared == null) {
            finish()
            return
        }
        // Outlives this screen: leaving at once must not lose the note.
        val saving = app.applicationScope.async(Dispatchers.IO) {
            runCatching { SharedNoteImporter.save(app, app.repository, shared) }
                .onFailure { Logger.w("ShareActivity", "shared note was not saved", it) }
                .getOrNull()
        }
        lifecycleScope.launch {
            val result = saving.await()
            val s = LanguageManager.currentStrings(app).actions
            val noteId = result?.noteId
            if (noteId == null) {
                Toast.makeText(app, s.shareFailed, Toast.LENGTH_LONG).show()
            } else {
                if (result.incomplete) Toast.makeText(app, s.shareIncomplete, Toast.LENGTH_LONG).show()
                app.syncTrigger.requestSync(SyncTrigger.TriggerReason.Share)
                startActivity(
                    Intent(this@ShareActivity, MainActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                        .putExtra(NoteAlarmScheduler.EXTRA_NOTE_ID, noteId)
                )
            }
            finish()
        }
    }
}
