package com.example.notes.widget

import android.content.Context
import android.content.Intent
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import com.example.notes.NotesApplication
import com.example.notes.R
import com.example.notes.alarm.NoteAlarmScheduler
import com.example.notes.data.local.NoteEntity
import com.example.notes.data.repository.NoteRepository
import com.example.notes.ui.components.formatReminderLabel
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.util.Logger
import com.example.notes.util.NotePreview
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Fills the widget's list. */
class NotesWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory =
        NotesWidgetFactory(applicationContext, (applicationContext as NotesApplication).repository)
}

internal class NotesWidgetFactory(
    private val context: Context,
    private val repository: NoteRepository
) : RemoteViewsService.RemoteViewsFactory {
    private var notes: List<NoteEntity> = emptyList()

    override fun onCreate() = Unit
    override fun onDestroy() = Unit

    /** The system calls this on a background thread and waits for it. */
    override fun onDataSetChanged() {
        runCatching {
            notes = runBlocking { WidgetNotes.pick(repository.allNotes.first(), System.currentTimeMillis()) }
        }.onFailure { Logger.w("NotesWidget", "widget notes were not read", it) }
    }

    override fun getCount() = notes.size
    override fun getViewTypeCount() = 1
    override fun hasStableIds() = true
    override fun getItemId(position: Int) = notes.getOrNull(position)?.id ?: -1L
    override fun getLoadingView(): RemoteViews? = null

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_note_row)
        val note = notes.getOrNull(position) ?: return views
        val s = LanguageManager.currentStrings(context)
        val title = note.title.trim()
        val preview = NotePreview.text(note.content).ifEmpty {
            when {
                NotePreview.hasImage(note.content) -> s.speedDialImage
                NotePreview.hasAudio(note.content) -> s.speedDialVoice
                title.isEmpty() -> s.actions.newNote
                else -> ""
            }
        }
        views.show(R.id.row_title, title)
        views.show(R.id.row_text, preview)
        views.show(R.id.row_reminder, note.reminderAt?.let { formatReminderLabel(it, s.reminders) }.orEmpty())
        views.setViewVisibility(R.id.row_pin, if (note.isPinned) View.VISIBLE else View.GONE)
        views.setOnClickFillInIntent(R.id.row, Intent().putExtra(NoteAlarmScheduler.EXTRA_NOTE_ID, note.id))
        return views
    }

    private fun RemoteViews.show(id: Int, text: String) {
        setViewVisibility(id, if (text.isEmpty()) View.GONE else View.VISIBLE)
        setTextViewText(id, text)
    }
}
