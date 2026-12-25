package com.example.notes.ui.edit

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.IntSize
import org.junit.Assert.assertEquals
import org.junit.Test

class NoteImageTest {

    @Test
    fun `a picture keeps its shape unless it is very tall or very wide`() {
        assertEquals(4f / 3f, shownAspectRatio(1600, 1200), 0.001f)
        assertEquals(1f, shownAspectRatio(500, 500), 0.001f)
        assertEquals(0.8f, shownAspectRatio(1080, 2400), 0.001f)
        assertEquals(3f, shownAspectRatio(9000, 500), 0.001f)
        assertEquals(4f / 3f, shownAspectRatio(0, 0), 0.001f)
    }

    @Test
    fun `a zoomed picture cannot be pushed off the screen`() {
        val screen = IntSize(1000, 2000)
        assertEquals(Offset(500f, -1000f), keepInside(Offset(9999f, -9999f), 2f, screen))
        assertEquals(Offset(10f, 20f), keepInside(Offset(10f, 20f), 2f, screen))
        assertEquals(0f, keepInside(Offset(50f, 50f), 1f, screen).getDistance(), 0f)
    }
}
