package com.example.notes.ui.edit

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import org.junit.Assert.assertEquals
import org.junit.Test

class AutoListHelperTest {

    @Test
    fun `typing 1 dot space at line start auto-indents`() {
        val oldText = "1."
        val newValue = TextFieldValue("1. ", TextRange(3))
        val result = AutoListHelper.apply(oldText, newValue)
        assertEquals("  1. ", result.text)
        assertEquals(TextRange(5), result.selection)
    }

    @Test
    fun `typing dash space at line start auto-indents`() {
        val oldText = "-"
        val newValue = TextFieldValue("- ", TextRange(2))
        val result = AutoListHelper.apply(oldText, newValue)
        assertEquals("  - ", result.text)
        assertEquals(TextRange(4), result.selection)
    }

    @Test
    fun `pressing enter on numbered item continues with next number and same indent`() {
        val oldText = "  1. Birinchi"
        val newValue = TextFieldValue("  1. Birinchi\n", TextRange(14))
        val result = AutoListHelper.apply(oldText, newValue)
        assertEquals("  1. Birinchi\n  2. ", result.text)
        assertEquals(TextRange(19), result.selection)
    }

    @Test
    fun `pressing enter on empty numbered item exits list`() {
        val oldText = "  1. Birinchi\n  2. "
        val newValue = TextFieldValue("  1. Birinchi\n  2. \n", TextRange(20))
        val result = AutoListHelper.apply(oldText, newValue)
        assertEquals("  1. Birinchi\n", result.text)
        assertEquals(TextRange(14), result.selection)
    }

    @Test
    fun `pressing enter on bullet item continues bullet`() {
        val oldText = "  - Non"
        val newValue = TextFieldValue("  - Non\n", TextRange(8))
        val result = AutoListHelper.apply(oldText, newValue)
        assertEquals("  - Non\n  - ", result.text)
        assertEquals(TextRange(12), result.selection)
    }

    @Test
    fun `pressing enter on empty bullet item exits list`() {
        val oldText = "  - Non\n  - "
        val newValue = TextFieldValue("  - Non\n  - \n", TextRange(13))
        val result = AutoListHelper.apply(oldText, newValue)
        assertEquals("  - Non\n", result.text)
        assertEquals(TextRange(8), result.selection)
    }

    @Test
    fun `paste or multi-char insert is untouched`() {
        val oldText = ""
        val newValue = TextFieldValue("1. Hello\n2. World", TextRange(17))
        val result = AutoListHelper.apply(oldText, newValue)
        assertEquals(newValue, result)
    }
}
