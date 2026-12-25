package com.example.notes.ui.edit

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Test

class EditorFieldStateTest {
    private fun v(text: String) = TextFieldValue(text, TextRange(text.length))

    @Test
    fun `letters typed before the screen catches up are kept`() {
        var stored = v("")
        val field = EditorFieldState(stored)
        for (c in "abc") field.edit(v(field.value.text + c), { stored = it }, { stored })
        // The screen now gets around to the update caused by "a".
        field.show(stored)
        assertEquals("abc", field.value.text)
    }

    @Test
    fun `undo and list markers reach the field`() {
        var stored = v("- one\n")
        val field = EditorFieldState(v("- one"))
        field.edit(v("- one\n"), { stored = v("- one\n- ") }, { stored })
        assertEquals("- one\n- ", field.value.text)
        stored = v("- one")
        field.show(stored)
        assertEquals("- one", field.value.text)
    }

    @Test
    fun `the keyboard keeps its unfinished word`() {
        var stored = v("")
        val field = EditorFieldState(stored)
        field.edit(TextFieldValue("sal", TextRange(3), TextRange(0, 3)), { stored = it.copy(composition = null) }, { stored })
        assertEquals(TextRange(0, 3), field.value.composition)
    }
}
