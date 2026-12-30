package com.example.notes.share

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.core.content.FileProvider
import com.example.notes.ui.edit.ContentBlock
import com.example.notes.ui.edit.RichDocumentAdapter
import com.example.notes.ui.util.loadImageBitmapFromUri
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Draws a note as a picture or a PDF, to be sent to another app. */
object NoteExporter {

    private const val BRAND = "Smart Notes"
    private const val PICTURE_WIDTH = 1080
    /** Longer notes do not fit one picture; they are sent as PDF. */
    private const val PICTURE_MAX_HEIGHT = 8000
    private const val PAGE_WIDTH = 595
    private const val PAGE_HEIGHT = 842

    class Result(
        val intent: Intent,
        /** Some picture of the note could not be read and was left out. */
        val incomplete: Boolean,
        /** A picture was asked for, but the note is too long for one. */
        val becamePdf: Boolean
    )

    private sealed class Part {
        class Words(val layout: StaticLayout) : Part()
        class Picture(val bitmap: Bitmap, val width: Int, val height: Int) : Part()
    }

    suspend fun export(
        context: Context,
        title: String,
        blocks: List<ContentBlock>,
        asPdf: Boolean,
        chooserTitle: String
    ): Result = withContext(Dispatchers.IO) {
        val images = HashMap<String, Bitmap>()
        var incomplete = false
        for (block in blocks.filterIsInstance<ContentBlock.ImageBlock>()) {
            val bitmap = loadImageBitmapFromUri(context, block.uri)?.asAndroidBitmap()
            if (bitmap == null) incomplete = true else images[block.id] = bitmap
        }

        var pdf = asPdf
        var parts = emptyList<Part>()
        if (!pdf) {
            parts = layout(title, blocks, images, PICTURE_WIDTH - 2 * 64, 36f)
            pdf = pictureHeight(parts) > PICTURE_MAX_HEIGHT
        }

        val folder = File(context.cacheDir, "share").apply {
            deleteRecursively()
            mkdirs()
        }
        val name = title.replace(Regex("""[^\p{L}\p{N} _-]"""), "").trim().take(40).ifEmpty { BRAND }
        val file = File(folder, if (pdf) "$name.pdf" else "$name.png")
        if (pdf) {
            writePdf(file, layout(title, blocks, images, PAGE_WIDTH - 2 * 48, 12f))
        } else {
            writePicture(file, parts)
        }

        val uri = FileProvider.getUriForFile(context, "${context.packageName}.share", file)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = if (pdf) "application/pdf" else "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri(name, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(send, chooserTitle)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION)
        Result(chooser, incomplete, becamePdf = pdf && !asPdf)
    }

    /** The lines of a text block as they look in the editor, without the storage marks. */
    internal fun shownText(block: ContentBlock.TextBlock): String {
        var number = 0
        return block.text.split("\n").mapIndexed { index, line ->
            val check = RichDocumentAdapter.parseChecklistLine(line)
            when {
                check.hasCheckbox || (block.isChecklist && line.isNotBlank()) ->
                    (if (check.checked) "☑ " else "☐ ") + check.cleanText
                line.isBlank() -> line
                block.listTypeForLine(index) == 1 && !line.startsWith("•") -> "• $line"
                block.listTypeForLine(index) == 2 && !line.first().isDigit() -> "${++number}. $line"
                else -> line
            }
        }.joinToString("\n")
    }

    private fun layout(
        title: String,
        blocks: List<ContentBlock>,
        images: Map<String, Bitmap>,
        width: Int,
        textSize: Float
    ): List<Part> {
        val body = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.rgb(33, 33, 33)
            this.textSize = textSize
        }
        val heading = TextPaint(body).apply {
            this.textSize = textSize * 1.5f
            typeface = Typeface.DEFAULT_BOLD
        }

        fun words(text: String, paint: TextPaint) = Part.Words(
            StaticLayout.Builder.obtain(text, 0, text.length, paint, width)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(0f, 1.25f)
                .build()
        )

        return buildList {
            if (title.isNotBlank()) add(words(title.trim(), heading))
            for (block in blocks) when (block) {
                is ContentBlock.TextBlock ->
                    if (block.text.isNotBlank()) add(words(shownText(block), body))
                is ContentBlock.ImageBlock -> images[block.id]?.let { bitmap ->
                    add(Part.Picture(bitmap, width, (bitmap.height.toLong() * width / bitmap.width).toInt()))
                }
                // A recording cannot be shown on paper.
                is ContentBlock.AudioBlock -> Unit
            }
        }
    }

    private fun Part.height(): Int = when (this) {
        is Part.Words -> layout.height
        is Part.Picture -> height
    }

    private fun pictureHeight(parts: List<Part>): Int = 64 + parts.sumOf { it.height() + 32 } + 100

    private fun brandPaint(size: Float) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(140, 140, 140)
        textSize = size
        textAlign = Paint.Align.RIGHT
    }

    private fun writePicture(file: File, parts: List<Part>) {
        val height = pictureHeight(parts)
        val bitmap = Bitmap.createBitmap(PICTURE_WIDTH, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.drawColor(Color.WHITE)
        var y = 64f
        for (part in parts) {
            canvas.save()
            canvas.translate(64f, y)
            when (part) {
                is Part.Words -> part.layout.draw(canvas)
                is Part.Picture -> canvas.drawBitmap(
                    part.bitmap, null, Rect(0, 0, part.width, part.height), Paint(Paint.FILTER_BITMAP_FLAG)
                )
            }
            canvas.restore()
            y += part.height() + 32
        }
        canvas.drawText(BRAND, PICTURE_WIDTH - 64f, height - 40f, brandPaint(30f))
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }

    private fun writePdf(file: File, parts: List<Part>) {
        val margin = 48
        val bottom = PAGE_HEIGHT - 64
        val document = PdfDocument()
        var number = 0
        var page: PdfDocument.Page? = null
        var y = margin

        fun finish() {
            page?.let {
                it.canvas.drawText(BRAND, PAGE_WIDTH - margin.toFloat(), PAGE_HEIGHT - 28f, brandPaint(10f))
                document.finishPage(it)
            }
            page = null
        }

        /** The canvas with room for [height] more, on a new page when needed. */
        fun room(height: Int): Canvas {
            if (page != null && y + height > bottom && y > margin) finish()
            val current = page ?: document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, ++number).create()
            ).also {
                page = it
                y = margin
            }
            return current.canvas
        }

        try {
            for (part in parts) {
                when (part) {
                    is Part.Words -> for (line in 0 until part.layout.lineCount) {
                        val top = part.layout.getLineTop(line)
                        val height = part.layout.getLineBottom(line) - top
                        val canvas = room(height)
                        canvas.save()
                        canvas.translate(margin.toFloat(), (y - top).toFloat())
                        canvas.clipRect(0, top, part.layout.width, top + height)
                        part.layout.draw(canvas)
                        canvas.restore()
                        y += height
                    }
                    is Part.Picture -> {
                        // A very tall picture is made small enough for one page.
                        val height = minOf(part.height, bottom - margin)
                        val width = (part.width.toLong() * height / part.height.coerceAtLeast(1)).toInt()
                        room(height).drawBitmap(
                            part.bitmap, null, Rect(margin, y, margin + width, y + height),
                            Paint(Paint.FILTER_BITMAP_FLAG)
                        )
                        y += height
                    }
                }
                y += 10
            }
            // A note with nothing to show still makes a valid file.
            if (number == 0) room(0)
            finish()
            file.outputStream().use { document.writeTo(it) }
        } finally {
            document.close()
        }
    }
}
