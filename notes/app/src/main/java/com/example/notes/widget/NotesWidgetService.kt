package com.example.notes.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.view.View
import android.widget.RemoteViews
import android.widget.RemoteViewsService
import androidx.core.graphics.scale
import androidx.core.net.toUri
import com.example.notes.NotesApplication
import com.example.notes.R
import com.example.notes.alarm.NoteAlarmScheduler
import com.example.notes.data.local.NoteEntity
import com.example.notes.data.repository.NoteRepository
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.ui.util.ImageDiskCache
import com.example.notes.ui.util.decodeSampledBitmap
import com.example.notes.util.Logger
import kotlinx.coroutines.runBlocking
import java.io.File

/** Fills the widget with its note. */
class NotesWidgetService : RemoteViewsService() {
    override fun onGetViewFactory(intent: Intent): RemoteViewsFactory = NotesWidgetFactory(
        applicationContext,
        (applicationContext as NotesApplication).repository,
        intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
    )
}

internal class NotesWidgetFactory(
    private val context: Context,
    private val repository: NoteRepository,
    private val widgetId: Int
) : RemoteViewsService.RemoteViewsFactory {
    private var note: NoteEntity? = null
    private var rows: List<WidgetRow> = emptyList()
    private var drawnPictures: Set<Int> = emptySet()

    override fun onCreate() = Unit
    override fun onDestroy() = Unit

    /** The system calls this on a background thread and waits for it. */
    override fun onDataSetChanged() {
        runCatching {
            val chosen = WidgetNoteStore.noteId(context, widgetId)
                ?.let { runBlocking { repository.getNoteById(it) } }
                // Not a deleted note, and not one of an account that has signed out.
                ?.takeIf { !it.isTrashed && it.deletedAt == null && it.userId == repository.activeUserId() }
            val locked = chosen != null && runBlocking { repository.isNoteLocked(chosen.id) }
            val content = chosen?.let { WidgetNoteContent.rows(it.content) }.orEmpty()
            val title = chosen?.title?.trim().orEmpty()
            note = chosen
            rows = when {
                chosen == null -> emptyList()
                locked -> LanguageManager.currentStrings(context).actions.folders.let {
                    listOf(WidgetRow.Text("🔒 ${it.lockedNote}"), WidgetRow.Text(it.lockedNoteText))
                }
                title.isNotEmpty() -> listOf(WidgetRow.Text(title)) + content
                content.isEmpty() -> listOf(WidgetRow.Text(LanguageManager.currentStrings(context).untitled))
                else -> content
            }
            drawnPictures = rows.indices.filter { rows[it] is WidgetRow.Picture }.take(MAX_PICTURES).toSet()
        }.onFailure { Logger.w("NotesWidget", "the widget's note was not read", it) }
    }

    override fun getCount() = rows.size
    override fun getViewTypeCount() = 1
    override fun hasStableIds() = false
    override fun getItemId(position: Int) = position.toLong()
    override fun getLoadingView(): RemoteViews? = null

    override fun getViewAt(position: Int): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_row)
        val row = rows.getOrNull(position) ?: return views
        val s = LanguageManager.currentStrings(context)
        val isTitle = position == 0 && note?.title?.isNotBlank() == true
        val picture = (row as? WidgetRow.Picture)?.takeIf { position in drawnPictures }?.let { picture(it.uri) }
        val text = when (row) {
            is WidgetRow.Text -> row.text
            is WidgetRow.Picture -> "🖼 ${s.speedDialImage}"
            WidgetRow.Voice -> "🎤 ${s.speedDialVoice}"
        }
        views.show(R.id.row_title, isTitle)
        views.show(R.id.row_text, !isTitle && picture == null)
        views.show(R.id.row_picture, picture != null)
        when {
            picture != null -> {
                views.setImageViewBitmap(R.id.row_picture, picture)
                views.setContentDescription(R.id.row_picture, s.speedDialImage)
            }
            else -> views.setTextViewText(if (isTitle) R.id.row_title else R.id.row_text, text)
        }
        note?.let { views.setOnClickFillInIntent(R.id.row, Intent().putExtra(NoteAlarmScheduler.EXTRA_NOTE_ID, it.id)) }
        return views
    }

    private fun RemoteViews.show(id: Int, visible: Boolean) =
        setViewVisibility(id, if (visible) View.VISIBLE else View.GONE)

    /** Only what is already on the phone: the home screen must not wait for the network. */
    private fun picture(address: String): Bitmap? = runCatching {
        val uri = address.toUri()
        val file = when (uri.scheme) {
            "http", "https" -> ImageDiskCache.getCacheFile(context, address)
            "file" -> File(uri.path.orEmpty())
            else -> return null
        }
        if (file.length() == 0L) return null
        val whole = decodeSampledBitmap(file.absolutePath, PICTURE_SIDE, PICTURE_SIDE) ?: return null
        // As in the note itself: a tall picture shows its top part, as wide as the text.
        val height = minOf(whole.height, (whole.width * TALLEST).toInt().coerceAtLeast(1))
        val full = if (height < whole.height) Bitmap.createBitmap(whole, 0, 0, whole.width, height) else whole
        val ratio = PICTURE_SIDE.toFloat() / maxOf(full.width, full.height)
        if (ratio >= 1f) {
            full
        } else {
            full.scale((full.width * ratio).toInt().coerceAtLeast(1), (full.height * ratio).toInt().coerceAtLeast(1))
        }
    }.getOrNull()

    private companion object {
        /** Android limits the memory of all pictures in one widget. */
        const val MAX_PICTURES = 4
        const val PICTURE_SIDE = 640
        const val TALLEST = 1.25f
    }
}
