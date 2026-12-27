package com.example.notes.util

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Which locked note is open now; at most one. Never stored: a new start of the
 * app begins locked. The note closes as soon as it or the app is left.
 */
object NoteLock {
    /**
     * The server and older versions know a lock only together with a folder
     * name, so every locked note has this one. The user never sees it.
     */
    const val FOLDER = "locked"

    /** How long the app may be away while the user chooses a picture for the note. */
    internal const val PICKER_MS = 60_000L

    private val _openNote = MutableStateFlow(0L)
    val openNote: StateFlow<Long> = _openNote.asStateFlow()

    private var choosing = false
    private var leftAt = 0L

    fun open(noteId: Long) {
        _openNote.value = noteId
    }

    fun close() {
        _openNote.value = 0L
    }

    /** Leaves another note open: one screen may slide in while the other goes. */
    fun close(noteId: Long) {
        _openNote.compareAndSet(noteId, 0L)
    }

    /** The app itself is about to open the system's picture screen. */
    fun pickerOpened() {
        choosing = true
    }

    fun pickerClosed() {
        choosing = false
    }

    fun onAppHidden(now: Long = SystemClock.elapsedRealtime()) {
        if (choosing) leftAt = now else close()
    }

    fun onAppShown(now: Long = SystemClock.elapsedRealtime()) {
        if (choosing && now - leftAt >= PICKER_MS) close()
        choosing = false
    }
}
