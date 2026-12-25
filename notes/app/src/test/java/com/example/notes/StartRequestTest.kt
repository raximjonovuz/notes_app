package com.example.notes

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.core.content.pm.ShortcutManagerCompat
import androidx.test.core.app.ApplicationProvider
import com.example.notes.alarm.NoteAlarmScheduler
import com.example.notes.ui.i18n.AppLanguage
import com.example.notes.ui.i18n.LanguageManager
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = TestNotesApplication::class)
class StartRequestTest {
    private val nothing: Pair<Long?, StartAction?> = null to null

    private fun activity(intent: Intent) = Robolectric.buildActivity(Activity::class.java, intent).get()

    @Test
    fun `an action is given out once`() {
        val activity = activity(Intent(StartAction.VOICE.intentAction))
        assertEquals(null to StartAction.VOICE, activity.takeStartRequest())
        assertEquals(nothing, activity.takeStartRequest())
    }

    @Test
    fun `a note is given out once`() {
        val activity = activity(Intent().putExtra(NoteAlarmScheduler.EXTRA_NOTE_ID, 5L))
        assertEquals(5L to null, activity.takeStartRequest())
        assertEquals(nothing, activity.takeStartRequest())
    }

    @Test
    fun `reopening from recent apps repeats nothing`() {
        val intent = Intent(StartAction.NEW_NOTE.intentAction).addFlags(Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY)
        assertEquals(nothing, activity(intent).takeStartRequest())
        assertEquals(nothing, activity(Intent(Intent.ACTION_MAIN)).takeStartRequest())
    }

    @Test
    fun `shortcut names follow the app language`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        fun labels() = ShortcutManagerCompat.getDynamicShortcuts(context).sortedBy { it.rank }.map { it.shortLabel }
        LanguageManager.setLanguage(context, AppLanguage.RU)
        assertEquals(listOf("Новая заметка", "Список", "Голосовая", "Поиск"), labels())
        LanguageManager.setLanguage(context, AppLanguage.UZ)
        assertEquals("Yangi qayd", labels().first())
    }
}
