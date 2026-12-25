package com.example.notes.util

import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Whether the locked folders are open now. Never stored: a new start of the
 * app begins locked. They also close when the app has been out of sight for
 * longer than it takes to pick a picture or answer a message.
 */
object FolderLock {
    internal const val STAYS_OPEN_MS = 60_000L

    private val _unlocked = MutableStateFlow(false)
    val unlocked: StateFlow<Boolean> = _unlocked.asStateFlow()

    private var leftAt = 0L

    fun unlock() {
        _unlocked.value = true
    }

    fun lock() {
        _unlocked.value = false
    }

    fun onAppHidden(now: Long = SystemClock.elapsedRealtime()) {
        leftAt = now
    }

    fun onAppShown(now: Long = SystemClock.elapsedRealtime()) {
        if (now - leftAt >= STAYS_OPEN_MS) lock()
    }
}
