package com.example.notes.data.local

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

data class NoteFolder(val name: String, val count: Int, val locked: Boolean)

/**
 * Folders made on this phone. A folder with notes is known from the notes
 * themselves; this keeps the empty ones, per account.
 */
object FolderStore {
    const val MAX_NAME = 60

    private val _changes = MutableStateFlow(0)
    val changes: StateFlow<Int> = _changes.asStateFlow()

    private fun prefs(context: Context, userId: Int) =
        context.getSharedPreferences("folders_$userId", Context.MODE_PRIVATE)

    /** Name -> locked. */
    fun all(context: Context, userId: Int): Map<String, Boolean> =
        prefs(context, userId).all.mapValues { it.value == true }

    fun put(context: Context, userId: Int, name: String, locked: Boolean) = change(context, userId) {
        putBoolean(name, locked)
    }

    fun remove(context: Context, userId: Int, name: String) = change(context, userId) { remove(name) }

    fun clear(context: Context, userId: Int) = change(context, userId) { clear() }

    /** The guest signed in: the folders go along with the notes. */
    fun moveGuestTo(context: Context, userId: Int) {
        val guest = all(context, 0)
        if (guest.isEmpty()) return
        guest.forEach { (name, locked) -> put(context, userId, name, locked) }
        clear(context, 0)
    }

    private fun change(context: Context, userId: Int, edit: android.content.SharedPreferences.Editor.() -> Unit) {
        prefs(context, userId).edit { edit() }
        _changes.value++
    }
}
