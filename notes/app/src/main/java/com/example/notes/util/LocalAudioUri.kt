package com.example.notes.util

import android.content.Context
import com.example.notes.ui.edit.ContentBlock
import com.example.notes.ui.edit.parseBlocksFromContent
import com.example.notes.ui.edit.serializeBlocksToContent

/**
 * Helper for local audio recording URIs (`file://<filesDir>/audios/...`)
 * and wire sanitization (`pending-audio:<basename>`), mirroring [LocalImageUri].
 */
object LocalAudioUri {

    const val MARKER_PREFIX = "pending-audio:"

    fun newPrefix(context: Context): String =
        "file://" + context.filesDir.absolutePath + "/audios/"

    fun isLocalAudioUri(uri: String, context: Context): Boolean =
        uri.startsWith(newPrefix(context)) ||
            (uri.startsWith("file://") && uri.contains("/audios/"))

    fun isMarker(uri: String): Boolean = uri.startsWith(MARKER_PREFIX)

    fun toMarker(uri: String): String =
        MARKER_PREFIX + uri.substringAfterLast('/').substringAfterLast('\\')

    fun sanitizeForWire(content: String, context: Context): String {
        if (content.isEmpty()) return content
        val blocks = parseBlocksFromContent(content)
        var mutated = false
        val sanitized = blocks.map { block ->
            if (block is ContentBlock.AudioBlock &&
                block.uri.isNotEmpty() &&
                isLocalAudioUri(block.uri, context)
            ) {
                mutated = true
                block.copy(uri = toMarker(block.uri))
            } else block
        }
        if (!mutated) return content
        return serializeBlocksToContent(sanitized)
    }
}
