package com.example.notes.util

import kotlinx.coroutines.CoroutineExceptionHandler

/**
 * For work nobody is looking at (sync, alarms, clean-up). Without it one
 * failed database or file call there closes the whole app; the next run
 * tries again anyway.
 */
val BackgroundErrors = CoroutineExceptionHandler { _, error ->
    Logger.w("Background", "background work failed", error)
}
