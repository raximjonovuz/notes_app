package com.example.notes.ui.voice

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.File
import java.util.UUID

data class RecorderUiState(
    val isRecording: Boolean = false,
    val isPaused: Boolean = false,
    val elapsedMs: Long = 0L,
    val amplitudes: List<Float> = emptyList(),
    val recordedFilePath: String? = null,
    val error: String? = null
)

/**
 * Records AAC/M4A voice notes into `filesDir/audios/` while emitting
 * real-time amplitude bars for the live waveform UI.
 */
class AudioRecorderManager(
    private val context: Context,
    private val scope: CoroutineScope
) {
    private val _state = MutableStateFlow(RecorderUiState())
    val state: StateFlow<RecorderUiState> = _state.asStateFlow()

    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var meterJob: Job? = null
    private var segmentStartMs: Long = 0L
    private var accumulatedMs: Long = 0L

    fun startRecording() {
        stopInternal(deleteFile = true)

        val dir = File(context.filesDir, "audios").apply { if (!exists()) mkdirs() }
        val file = File(dir, "voice_${UUID.randomUUID()}.m4a")
        outputFile = file

        try {
            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioSamplingRate(44100)
            mr.setAudioEncodingBitRate(96000)
            mr.setOutputFile(file.absolutePath)
            mr.prepare()
            mr.start()

            recorder = mr
            accumulatedMs = 0L
            segmentStartMs = System.currentTimeMillis()
            _state.value = RecorderUiState(
                isRecording = true,
                isPaused = false,
                elapsedMs = 0L,
                amplitudes = emptyList(),
                recordedFilePath = null,
                error = null
            )
            startMeterLoop()
        } catch (t: Throwable) {
            com.example.notes.util.Logger.w("AudioRecorder", "Recording did not start: ${t.message}")
            stopInternal(deleteFile = true)
            _state.value = RecorderUiState(error = com.example.notes.ui.i18n.LanguageManager.currentStrings(context).actions.microphoneError)
        }
    }

    fun pauseRecording() {
        val mr = recorder ?: return
        if (!_state.value.isRecording || _state.value.isPaused) return
        try {
            mr.pause()
            accumulatedMs += (System.currentTimeMillis() - segmentStartMs).coerceAtLeast(0L)
            meterJob?.cancel()
            _state.value = _state.value.copy(
                isPaused = true,
                elapsedMs = accumulatedMs
            )
        } catch (_: Throwable) {
            // Ignore on OEMs that reject pause
        }
    }

    fun resumeRecording() {
        val mr = recorder ?: return
        if (!_state.value.isRecording || !_state.value.isPaused) return
        try {
            mr.resume()
            segmentStartMs = System.currentTimeMillis()
            _state.value = _state.value.copy(isPaused = false)
            startMeterLoop()
        } catch (_: Throwable) {
            // Ignore
        }
    }

    /**
     * Stops active recording and returns `Pair(filePath, durationMs)` or null if invalid.
     */
    fun stopRecording(): Pair<String, Long>? {
        meterJob?.cancel()
        val mr = recorder
        val file = outputFile
        val totalMs = if (_state.value.isRecording && !_state.value.isPaused) {
            accumulatedMs + (System.currentTimeMillis() - segmentStartMs).coerceAtLeast(0L)
        } else {
            accumulatedMs
        }

        recorder = null
        var stopSucceeded = true
        try {
            mr?.stop()
        } catch (_: Throwable) {
            // stop() throws if stopped too quickly (< ~300ms); file lacks moov atom.
            stopSucceeded = false
        }
        try {
            mr?.release()
        } catch (_: Throwable) {
        }

        if (!stopSucceeded) {
            runCatching { file?.delete() }
            outputFile = null
        }

        val valid = stopSucceeded && file != null && file.exists() && file.length() > 0L
        val finalDuration = totalMs.coerceAtLeast(1000L)
        _state.value = _state.value.copy(
            isRecording = false,
            isPaused = false,
            elapsedMs = finalDuration,
            recordedFilePath = if (valid) file!!.absolutePath else null
        )
        return if (valid) file!!.absolutePath to finalDuration else null
    }

    fun cancelAndDiscard() {
        stopInternal(deleteFile = true)
        _state.value = RecorderUiState()
    }

    fun resetState() {
        stopInternal(deleteFile = false)
        _state.value = RecorderUiState()
    }

    @androidx.annotation.VisibleForTesting
    internal fun setOutputFileForTest(file: File) {
        outputFile = file
    }

    private fun stopInternal(deleteFile: Boolean) {
        meterJob?.cancel()
        val mr = recorder
        recorder = null
        try {
            mr?.stop()
        } catch (_: Throwable) {
        }
        try {
            mr?.release()
        } catch (_: Throwable) {
        }
        if (deleteFile) {
            runCatching { outputFile?.delete() }
        }
        // Always detach outputFile so a subsequent onDispose/cancelAndDiscard
        // never deletes a recording that was already handed off to a note.
        outputFile = null
    }

    private fun startMeterLoop() {
        meterJob?.cancel()
        meterJob = scope.launch(Dispatchers.Main.immediate) {
            while (isActive) {
                val mr = recorder ?: break
                val rawAmp = runCatching { mr.maxAmplitude }.getOrDefault(0)
                val normalized = (rawAmp / 16000f).coerceIn(0.08f, 1.0f)
                val elapsed = accumulatedMs + (System.currentTimeMillis() - segmentStartMs).coerceAtLeast(0L)
                val nextBars = (_state.value.amplitudes + normalized).takeLast(36)
                _state.value = _state.value.copy(
                    elapsedMs = elapsed,
                    amplitudes = nextBars
                )
                delay(75L)
            }
        }
    }
}
