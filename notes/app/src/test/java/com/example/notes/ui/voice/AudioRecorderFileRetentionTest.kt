package com.example.notes.ui.voice

import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = com.example.notes.TestNotesApplication::class)
class AudioRecorderFileRetentionTest {

    @Test
    fun `resetState detaches saved file so subsequent cancelAndDiscard does not delete it`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dir = File(context.filesDir, "audios").apply { mkdirs() }
        val savedFile = File(dir, "voice_retained_test.m4a").apply {
            writeBytes(byteArrayOf(0x00, 0x00, 0x00, 0x10, 0x66, 0x74, 0x79, 0x70))
        }
        assertTrue(savedFile.exists())

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val manager = AudioRecorderManager(context, scope)
        manager.setOutputFileForTest(savedFile)

        // Mimic "Qaydga saqlash" followed by BottomSheet onDispose -> cancelAndDiscard()
        manager.resetState()
        manager.cancelAndDiscard()

        assertTrue("Saved audio file must NOT be deleted on sheet dismiss", savedFile.exists())
        savedFile.delete()
    }

    @Test
    fun `cancelAndDiscard without resetState deletes discarded recording`() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val dir = File(context.filesDir, "audios").apply { mkdirs() }
        val discardedFile = File(dir, "voice_discarded_test.m4a").apply {
            writeBytes(byteArrayOf(1, 2, 3, 4))
        }
        assertTrue(discardedFile.exists())

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val manager = AudioRecorderManager(context, scope)
        manager.setOutputFileForTest(discardedFile)

        manager.cancelAndDiscard()

        assertFalse("Discarded audio file should be deleted", discardedFile.exists())
    }
}
