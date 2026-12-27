package com.example.notes.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.notes.NotesApplication
import com.example.notes.data.local.NoteEntity
import com.example.notes.ui.i18n.appStrings
import com.example.notes.ui.theme.NotesTheme
import com.example.notes.util.NotePreview

/**
 * Asks which note a widget shows. The launcher opens it for a new widget;
 * from the settings there is no widget yet, and one is made for the note.
 */
class WidgetNoteActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID
        )
        val forWidget = widgetId != AppWidgetManager.INVALID_APPWIDGET_ID
        val result = Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId)
        // Leaving without a choice: the launcher does not add the widget.
        setResult(Activity.RESULT_CANCELED, result)
        if (forWidget && !NotesWidget.isOurs(this, widgetId)) {
            finish()
            return
        }
        enableEdgeToEdge()
        val repository = (applicationContext as NotesApplication).repository
        setContent {
            NotesTheme {
                val notes by repository.allNotes.collectAsStateWithLifecycle(initialValue = null)
                WidgetNoteScreen(
                    notes = notes,
                    onClose = ::finish,
                    onChoose = { note ->
                        if (forWidget) {
                            NotesWidget.show(this, widgetId, note.id)
                            setResult(Activity.RESULT_OK, result)
                        } else {
                            NotesWidget.requestPin(this, note.id)
                        }
                        finish()
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun WidgetNoteScreen(notes: List<NoteEntity>?, onClose: () -> Unit, onChoose: (NoteEntity) -> Unit) {
    val s = appStrings()
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(s.actions.widgetChoose, style = MaterialTheme.typography.titleMedium) },
                navigationIcon = {
                    IconButton(onClick = onClose) { Icon(Icons.Filled.Close, contentDescription = s.cancel) }
                }
            )
        }
    ) { padding ->
        if (notes?.isEmpty() == true) {
            Box(Modifier.fillMaxSize().padding(padding), contentAlignment = Alignment.Center) {
                Text(s.actions.widgetEmpty, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = padding) {
            items(notes.orEmpty(), key = { it.id }) { note ->
                val preview = if (note.isLocked) "🔒 " + s.actions.lock.lockedNote
                else remember(note.content) { NotePreview.text(note.content, 160) }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onChoose(note) }
                        .padding(horizontal = 20.dp, vertical = 14.dp)
                ) {
                    if (note.title.isNotBlank() || preview.isEmpty()) {
                        Text(
                            text = note.title.ifBlank { s.untitled },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (preview.isNotEmpty()) {
                        Text(
                            text = preview,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            }
        }
    }
}
