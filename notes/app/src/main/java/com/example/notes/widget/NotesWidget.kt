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
import com.example.notes.MainActivity
import com.example.notes.R
import com.example.notes.StartAction
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.util.Logger

/** Home screen widget: notes and near reminders, with buttons for a new note. */
class NotesWidget : AppWidgetProvider() {

    override fun onUpdate(context: Context, manager: AppWidgetManager, ids: IntArray) = update(context, manager, ids)

    companion object {
        fun refresh(context: Context) {
            val app = context.applicationContext
            runCatching {
                val manager = AppWidgetManager.getInstance(app) ?: return
                val ids = manager.getAppWidgetIds(ComponentName(app, NotesWidget::class.java))
                if (ids.isNotEmpty()) update(app, manager, ids)
            }.onFailure { Logger.w("NotesWidget", "widget was not refreshed", it) }
        }

        fun canPin(context: Context): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
            AppWidgetManager.getInstance(context)?.isRequestPinAppWidgetSupported == true

        /** The launcher asks the user where to put it. */
        fun requestPin(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O || !canPin(context)) return
            AppWidgetManager.getInstance(context)
                .requestPinAppWidget(ComponentName(context, NotesWidget::class.java), null, null)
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
            val s = LanguageManager.currentStrings(context)
            return RemoteViews(context.packageName, R.layout.widget_notes).apply {
                setTextViewText(R.id.widget_title, s.appName)
                setTextViewText(R.id.widget_empty, s.actions.widgetEmpty)
                setContentDescription(R.id.widget_new, s.actions.newNote)
                setContentDescription(R.id.widget_checklist, s.speedDialChecklist)
                setContentDescription(R.id.widget_voice, s.speedDialVoice)
                setOnClickPendingIntent(R.id.widget_title, open(context, null))
                setOnClickPendingIntent(R.id.widget_empty, open(context, StartAction.NEW_NOTE))
                setOnClickPendingIntent(R.id.widget_new, open(context, StartAction.NEW_NOTE))
                setOnClickPendingIntent(R.id.widget_checklist, open(context, StartAction.CHECKLIST))
                setOnClickPendingIntent(R.id.widget_voice, open(context, StartAction.VOICE))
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

        private fun mainIntent(context: Context) = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)

        private fun open(context: Context, action: StartAction?): PendingIntent {
            val intent = if (action == null) {
                // Like the app icon: brings back whatever was open.
                Intent(context, MainActivity::class.java)
                    .setAction(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            } else {
                mainIntent(context).setAction(action.intentAction)
            }
            return PendingIntent.getActivity(
                context, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        /** Mutable because the system adds the tapped note's id; it can only ever open our own screen. */
        private fun noteTemplate(context: Context): PendingIntent = PendingIntent.getActivity(
            context,
            0,
            mainIntent(context).setAction("com.example.notes.action.WIDGET_NOTE"),
            PendingIntent.FLAG_UPDATE_CURRENT or
                (if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0)
        )
    }
}
