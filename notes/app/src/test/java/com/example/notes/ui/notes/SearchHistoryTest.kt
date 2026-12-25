package com.example.notes.ui.notes

import org.junit.Assert.assertEquals
import org.junit.Test

class SearchHistoryTest {
    @Test
    fun `half-typed words saved by older versions are hidden`() {
        assertEquals(
            listOf("non", "sut"),
            SearchHistoryManager.withoutTypingSteps(listOf("non", "no", "n", "sut", "su"))
        )
    }

    @Test
    fun `separate searches stay`() {
        val searches = listOf("non olish", "non", "ish")
        assertEquals(searches, SearchHistoryManager.withoutTypingSteps(searches))
    }
}
