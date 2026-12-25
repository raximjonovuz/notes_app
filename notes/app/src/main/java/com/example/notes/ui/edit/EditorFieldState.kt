package com.example.notes.ui.edit

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.text.input.TextFieldValue

/** Text of one editor field, ahead of the ViewModel's copy by at most the current key press. */
class EditorFieldState internal constructor(initial: TextFieldValue) {
    private val state = mutableStateOf(initial)
    val value: TextFieldValue get() = state.value

    /**
     * Shows [stored] if it says something else than the field. Compares text
     * and cursor only: the ViewModel does not keep the keyboard's composition.
     */
    fun show(stored: TextFieldValue?) {
        if (stored != null && (stored.text != value.text || stored.selection != value.selection)) {
            state.value = stored
        }
    }

    /** A key press: update the field, pass it on, take back what the ViewModel made of it. */
    fun edit(newValue: TextFieldValue, send: (TextFieldValue) -> Unit, latest: () -> TextFieldValue?) {
        state.value = newValue
        send(newValue)
        show(latest())
    }
}

/**
 * Field state that follows outside changes (undo, toolbar, sync).
 *
 * [value] reaches the screen a frame or more after the user typed it, so it
 * may be older than the field; copying it back would erase the letters typed
 * since. It only signals that something changed, [latest] says what is stored now.
 */
@Composable
internal fun rememberEditorFieldState(
    blockId: String,
    value: TextFieldValue,
    latest: () -> TextFieldValue?
): EditorFieldState {
    val field = remember(blockId) { EditorFieldState(value) }
    LaunchedEffect(blockId, value) { field.show(latest()) }
    return field
}
