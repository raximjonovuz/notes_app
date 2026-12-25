package com.example.notes.widget

import com.example.notes.data.local.NoteEntity
import kotlin.math.abs

/** Which notes the widget shows, and in what order. */
object WidgetNotes {
    const val LIMIT = 25
    private const val DAY_MS = 24 * 60 * 60 * 1000L

    /** Reminders of the next and the last 24 hours, the soonest first; then as in the app's list. */
    fun pick(notes: List<NoteEntity>, now: Long): List<NoteEntity> {
        val (near, rest) = notes.partition { note -> note.reminderAt?.let { abs(it - now) <= DAY_MS } == true }
        return (near.sortedBy { it.reminderAt } +
            rest.sortedWith(compareByDescending<NoteEntity> { it.isPinned }.thenByDescending { it.updatedAt }))
            .take(LIMIT)
    }
}
