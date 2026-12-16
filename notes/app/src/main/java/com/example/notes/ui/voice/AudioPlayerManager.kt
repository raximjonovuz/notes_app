package com.example.notes.ui.voice

import android.content.Context
import android.media.MediaPlayer
import android.media.PlaybackParams
import com.example.notes.data.remote.ApiClient
import com.example.notes.util.Logger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

data class AudioPlaybackState(
    val activeUri: String? = null,
    val isPlaying: Boolean = false,
    val isLoading: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
    val errorUri: String? = null
)

/**
 * Shared MediaPlayer controller for inline [com.example.notes.ui.edit.ContentBlock.AudioBlock] cards.
 * Plays local `file://` recordings directly and fetches authenticated R2 `/files/audios/...` URLs
 * into `cacheDir/audio_cache/` once on demand.
 */
object AudioPlayerManager {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _state = MutableStateFlow(AudioPlaybackState())
    val state: StateFlow<AudioPlaybackState> = _state.asStateFlow()

    private var player: MediaPlayer? = null
    private var progressJob: Job? = null

    fun togglePlay(context: Context, uriString: String, fallbackDurationMs: Long = 0L) {
        val current = _state.value
        if (current.activeUri == uriString && player != null) {
            if (current.isPlaying) {
                runCatching { player?.pause() }
                progressJob?.cancel()
                _state.value = current.copy(isPlaying = false)
            } else {
                runCatching {
                    applySpeed(player, current.speed)
                    player?.start()
                }
                _state.value = current.copy(isPlaying = true)
                startProgressLoop()
            }
            return
        }

        stop()
        _state.value = AudioPlaybackState(
            activeUri = uriString,
            isLoading = true,
            durationMs = fallbackDurationMs,
            speed = current.speed
        )

        scope.launch {
            val resolvedPath = resolvePlayablePath(context.applicationContext, uriString)
            if (resolvedPath == null) {
                _state.value = AudioPlaybackState(
                    activeUri = null,
                    errorUri = uriString
                )
                return@launch
            }
            if (_state.value.activeUri != uriString) return@launch

            try {
                val mp = MediaPlayer().apply {
                    FileInputStream(File(resolvedPath)).use { fis ->
                        setDataSource(fis.fd)
                    }
                    prepare()
                    setOnCompletionListener {
                        progressJob?.cancel()
                        _state.value = _state.value.copy(
                            isPlaying = false,
                            positionMs = 0L
                        )
                        runCatching { seekTo(0) }
                    }
                }
                player = mp
                val dur = mp.duration.toLong().coerceAtLeast(fallbackDurationMs)
                mp.start()
                if (_state.value.speed != 1.0f) {
                    applySpeed(mp, _state.value.speed)
                }
                _state.value = _state.value.copy(
                    isLoading = false,
                    isPlaying = true,
                    durationMs = dur,
                    positionMs = 0L,
                    errorUri = null
                )
                startProgressLoop()
            } catch (e: Throwable) {
                Logger.w("AudioPlayerManager", "Playback failed for $uriString", e)
                stop()
                _state.value = AudioPlaybackState(errorUri = uriString, speed = _state.value.speed)
            }
        }
    }

    fun seekTo(uriString: String, positionMs: Long) {
        if (_state.value.activeUri != uriString) return
        val mp = player ?: return
        val clamped = positionMs.toInt().coerceIn(0, mp.duration.coerceAtLeast(0))
        runCatching { mp.seekTo(clamped) }
        _state.value = _state.value.copy(positionMs = clamped.toLong())
    }

    fun cycleSpeed() {
        val nextSpeed = when (_state.value.speed) {
            1.0f -> 1.5f
            1.5f -> 2.0f
            else -> 1.0f
        }
        _state.value = _state.value.copy(speed = nextSpeed)
        val mp = player
        if (mp != null && _state.value.isPlaying) {
            applySpeed(mp, nextSpeed)
        }
    }

    fun stop() {
        progressJob?.cancel()
        progressJob = null
        val mp = player
        player = null
        runCatching { mp?.stop() }
        runCatching { mp?.release() }
        _state.value = AudioPlaybackState(speed = _state.value.speed)
    }

    private fun applySpeed(mp: MediaPlayer?, speed: Float) {
        if (mp == null) return
        runCatching {
            val params = PlaybackParams().setSpeed(speed)
            mp.playbackParams = params
        }
    }

    private fun startProgressLoop() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (isActive) {
                val mp = player ?: break
                if (_state.value.isPlaying) {
                    val pos = runCatching { mp.currentPosition.toLong() }.getOrDefault(0L)
                    _state.value = _state.value.copy(positionMs = pos)
                }
                delay(120L)
            }
        }
    }

    private suspend fun resolvePlayablePath(context: Context, uriString: String): String? =
        withContext(Dispatchers.IO) {
            if (uriString.startsWith("file://")) {
                val path = android.net.Uri.parse(uriString).path ?: return@withContext null
                return@withContext if (File(path).exists()) path else null
            }
            if (uriString.startsWith("http://") || uriString.startsWith("https://")) {
                val cacheDir = File(context.cacheDir, "audio_cache").apply { if (!exists()) mkdirs() }
                val key = sha256Hex(uriString)
                val cached = File(cacheDir, "$key.m4a")
                if (cached.exists() && cached.length() > 0L) {
                    return@withContext cached.absolutePath
                }
                val bytes = ApiClient.downloadProtectedMedia(uriString).getOrNull() ?: return@withContext null
                if (bytes.isEmpty()) return@withContext null
                cached.writeBytes(bytes)
                return@withContext cached.absolutePath
            }
            null
        }

    private fun sha256Hex(text: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }
}
