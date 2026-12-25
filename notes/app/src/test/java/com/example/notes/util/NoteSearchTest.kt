package com.example.notes.util

import com.example.notes.data.local.NoteEntity
import com.example.notes.ui.edit.ContentBlock
import com.example.notes.ui.edit.serializeBlocksToContent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteSearchTest {
    private fun note(id: Long, title: String, vararg blocks: ContentBlock) =
        NoteEntity(id = id, title = title, content = serializeBlocksToContent(blocks.toList()))

    private val bread = note(
        1, "Bozor",
        ContentBlock.TextBlock(text = "Non olish"),
        ContentBlock.ImageBlock(uri = "https://notes.example/files/a.jpg")
    )
    private val son = note(2, "Reja", ContentBlock.TextBlock(text = "O\u02BBg\u02BBlimga kitob, Молоко и ёлка"))

    private fun find(query: String) = NoteSearch.Index().filter(listOf(bread, son), query).map { it.id }

    @Test
    fun `words of the stored format are not found`() {
        for (q in listOf("al", "text", "https", "start", "BODY", "jpg", "%")) {
            assertEquals(q, emptyList<Long>(), find(q))
        }
    }

    @Test
    fun `title and text are found in any case`() {
        assertEquals(listOf(1L), find("bozor"))
        assertEquals(listOf(1L), find(" NON olish "))
        assertEquals(listOf(2L), find("молоко"))
        assertEquals(listOf(2L), find("Елка"))
    }

    @Test
    fun `every kind of apostrophe matches`() {
        for (q in listOf("o'g'lim", "o\u2018g\u2018lim", "O\u02BBG\u02BBLIM", "o`g`lim")) assertEquals(q, listOf(2L), find(q))
    }

    @Test
    fun `edited note is searched by its new text`() {
        val index = NoteSearch.Index()
        assertEquals(1, index.filter(listOf(bread), "non").size)
        val edited = bread.copy(content = serializeBlocksToContent(listOf(ContentBlock.TextBlock(text = "Sut"))))
        assertEquals(0, index.filter(listOf(edited), "non").size)
        assertEquals(1, index.filter(listOf(edited), "sut").size)
    }

    @Test
    fun `photo filter sees photos that came from sync`() {
        assertTrue(NoteSearch.hasImage(bread)) // imageUris is empty for pulled notes
        assertFalse(NoteSearch.hasImage(son))
    }

    @Test
    fun `highlight positions point into the original text`() {
        val text = "Bu o\u02BBg\u02BBil, yana O'G'IL"
        assertEquals(listOf("o\u02BBg\u02BBil", "O'G'IL"), NoteSearch.findAll(text, "o'g'il").map { text.substring(it) })
    }
}
