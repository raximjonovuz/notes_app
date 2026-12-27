package com.example.notes.ui.lock

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import com.example.notes.ui.i18n.appStrings
import com.example.notes.util.NoteLock

/**
 * Shows [content] only while the note may be seen. [locked] is null until it is
 * known. Once shown, the content stays alive under the lock, so that a chosen
 * picture or unsaved text is not lost when the app was left.
 */
@Composable
fun LockGate(noteId: Long, userId: Int, locked: Boolean?, onLeave: () -> Unit, content: @Composable () -> Unit) {
    // Not the lifecycle kind: the note must be closed before the first picture after a return.
    val openNote by NoteLock.openNote.collectAsState()
    val activity = LocalActivity.current
    DisposableEffect(noteId) {
        onDispose { if (activity?.isChangingConfigurations != true) NoteLock.close(noteId) }
    }

    var shown by remember { mutableStateOf(false) }
    if (locked == null && !shown) return
    val closed = locked == true && openNote != noteId
    if (!closed) SideEffect { shown = true }

    if (locked == true) SecureWindow()
    if (shown || !closed) {
        Box(Modifier.fillMaxSize().drawWithContent { if (!closed) drawContent() }) { content() }
    }
    if (closed) {
        PinDialog(
            userId = userId,
            title = appStrings().actions.lock.closedTitle,
            onCancel = onLeave,
            onDone = { NoteLock.open(noteId) }
        )
    }
}

/** Two screens can be secret at once while one slides over the other. */
private var secretScreens = 0

/** No screenshots, and nothing readable among the recent apps. */
@Composable
private fun SecureWindow() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        if (secretScreens++ == 0) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { if (--secretScreens == 0) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}
