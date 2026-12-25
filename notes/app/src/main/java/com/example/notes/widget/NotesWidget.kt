package com.example.notes.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.RemoteViews
import androidx.core.content.edit
import com.example.notes.MainActivity
import com.example.notes.R
import com.example.notes.alarm.NoteAlarmScheduler
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.util.Logger

/** Which note each widget on the home screen shows. */
internal object WidgetNoteStore {
    private fun prefs(context: Context) = context.getSharedPreferences("widget_notes", Context.MODE_PRIVATE)

    fun noteId(context: Context, widgetId: Int): Long? =
        prefs(context).getLong(widgetId.toString(), 0L).takeIf { it > 0L }

    fun set(context: Context, widgetId: Int, noteId: Long) =
        prefs(context).edit { putLong(widgetId.toString(), noteId) }

    fun remove(context: Context, widgetIds: IntArray) =
        prefs(context).edit { widgetIds.forEach { remove(it.toString()) } }

    /** A new phone gives the widgets of the old one new numbers. */
    fun renumber(context: Context, old: IntArray, new: IntArray) {
        val notes = old.map { noteId(context, it) }
        prefs(context).edit {
            old.forEach { remove(it.toString()) }
            notes.zip(new.asList()).forEach { (note, id) -> if (note != null) putLong(id.toString(), note) }
        }
    }
}

/** Home screen widget: one note the user chose, whole and only for reading. A tap opens it. */
class NotesWidget : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_PLACED) return super.onReceive(context, intent)
        val widgetId = intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        val noteId = intent.getLongExtra(NoteAlarmScheduler.EXTRA_NOTE_ID, 0L)
        if (widgetId != AppWidgetManager.INVALID_APPWIDGET_ID && noteId > 0L) show(context, widgetId, noteId)
    }

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = update(context, manager, ids)

    override fun onDeleted(context: Context, ids: IntArray) = WidgetNoteStore.remove(context, ids)

    override fun onRestored(context: Context, oldIds: IntArray, newIds: IntArray) {
        WidgetNoteStore.renumber(context, oldIds, newIds)
        update(context, AppWidgetManager.getInstance(context) ?: return, newIds)
    }

    companion object {
        private const val ACTION_PLACED = "com.example.notes.action.WIDGET_PLACED"

        fun refresh(context: Context) {
            val app = context.applicationContext
            runCatching {
                val manager = AppWidgetManager.getInstance(app) ?: return
                val ids = manager.getAppWidgetIds(ComponentName(app, NotesWidget::class.java))
                if (ids.isNotEmpty()) update(app, manager, ids)
            }.onFailure { Logger.w("NotesWidget", "widget was not refreshed", it) }
        }

        fun show(context: Context, widgetId: Int, noteId: Long) {
            WidgetNoteStore.set(context, widgetId, noteId)
            update(context, AppWidgetManager.getInstance(context) ?: return, intArrayOf(widgetId))
        }

        fun isOurs(context: Context, widgetId: Int): Boolean =
            AppWidgetManager.getInstance(context)?.getAppWidgetInfo(widgetId)?.provider ==
                ComponentName(context, NotesWidget::class.java)

        fun canPin(context: Context): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true

        /** The launcher asks the user where to put it and then reports the new widget's number. */
        fun requestPin(context: Context, noteId: Long) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !canPin(context)) return
            val placed = PendingIntent.getBroadcast(
                context,
                noteId.toInt(),
                Intent(context, NotesWidget::class.java)
                    .setAction(ACTION_PLACED)
                    .putExtra(NoteAlarmScheduler.EXTRA_NOTE_ID, noteId),
                PendingIntent.FLAG_UPDATE_CURRENT or mutable()
            )
            AppWidgetManager.getInstance(context)
                .requestPinAppWidget(ComponentName(context, NotesWidget::class.java), null, placed)
        }

        @Suppress("DEPRECATION") // The replacements need Android 12; this way works on every version.
        private fun update(context: Context, manager: AppWidgetManager, ids: IntArray) {
            for (id in ids) {
                manager.updateAppWidget(id, views(context, id))
            }
            manager.notifyAppWidgetViewDataChanged(ids, R.id.widget_list)
        }

        @Suppress("DEPRECATION")
        private fun views(context: Context, id: Int): RemoteViews {
            val s = LanguageManager.currentStrings(context).actions
            val chosen = WidgetNoteStore.noteId(context, id) != null
            return RemoteViews(context.packageName, R.layout.widget_notes).apply {
                setTextViewText(R.id.widget_empty, if (chosen) s.widgetNoteGone else s.widgetTapToChoose)
                setOnClickPendingIntent(R.id.widget_empty, choose(context, id))
                setRemoteAdapter(
                    R.id.widget_list,
                    Intent(context, NotesWidgetService::class.java)
                        .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id)
                        // Extras alone do not make intents different, and widgets would share one list.
                        .setData(Uri.parse("widget:$id"))
                )
                setEmptyView(R.id.widget_list, R.id.widget_empty)
                setPendingIntentTemplate(R.id.widget_list, noteTemplate(context))
            }
        }

        private fun choose(context: Context, id: Int): PendingIntent = PendingIntent.getActivity(
            context,
            id,
            Intent(context, WidgetNoteActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, id),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        private fun mutable() = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0

        /** Mutable because the system adds the tapped note's id; it can only ever open our own screen. */
        private fun noteTemplate(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            0,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .setAction("com.example.notes.action.WIDGET_NOTE"),
            PendingIntent.FLAG_UPDATE_CURRENT or mutable()
        )
    }
}
