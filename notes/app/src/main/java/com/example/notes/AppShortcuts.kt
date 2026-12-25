package com.example.notes

import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.core.graphics.drawable.IconCompat
import com.example.notes.ui.i18n.LanguageManager
import com.example.notes.util.Logger

/** What a long press on the app icon can start. */
enum class StartAction {
    NEW_NOTE, CHECKLIST, VOICE, SEARCH;

    val intentAction: String get() = "com.example.notes.action.$name"

    companion object {
        fun from(intentAction: String?): StartAction? = entries.find { it.intentAction == intentAction }
    }
}

object AppShortcuts {

    /** Set from code, not XML, so that the names follow the language chosen in the app. */
    fun refresh(context: Context) {
        val app = context.applicationContext
        val s = LanguageManager.currentStrings(app)
        fun shortcut(action: StartAction, label: String, icon: Int, rank: Int) =
            ShortcutInfoCompat.Builder(app, action.name.lowercase())
                .setShortLabel(label)
                .setIcon(IconCompat.createWithResource(app, icon))
                .setRank(rank)
                .setIntent(
                    Intent(app, MainActivity::class.java)
                        .setAction(action.intentAction)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                )
                .build()
        runCatching {
            ShortcutManagerCompat.setDynamicShortcuts(
                app,
                listOf(
                    shortcut(StartAction.NEW_NOTE, s.actions.newNote, R.drawable.ic_shortcut_note, 0),
                    shortcut(StartAction.CHECKLIST, s.speedDialChecklist, R.drawable.ic_shortcut_checklist, 1),
                    shortcut(StartAction.VOICE, s.speedDialVoice, R.drawable.ic_shortcut_voice, 2),
                    shortcut(StartAction.SEARCH, s.actions.search, R.drawable.ic_shortcut_search, 3)
                )
            )
        }.onFailure { Logger.w("AppShortcuts", "shortcuts were not set", it) }
    }
}
