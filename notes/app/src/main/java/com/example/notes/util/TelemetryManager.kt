package com.example.notes.util

import android.content.Context
import android.os.Build
import com.example.notes.BuildConfig
import com.example.notes.data.remote.ApiClient
import java.util.Locale
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * V5.4 — Google Play Data Safety & GDPR compliant session telemetry tracker.
 *
 * Key compliance guarantees:
 *   - Uses a random app-scoped UUID (`install_id`) stored in sandboxed
 *     SharedPreferences (automatically wiped on app uninstall or data clear).
 *   - Never accesses IMEI, MAC address, SIM serial, or ANDROID_ID.
 *   - Tracks both anonymous and logged-in sessions (`ApiClient` attaches the
 *     Bearer JWT only if the user is authenticated).
 *   - Never transmits private note contents or personal media.
 */
object TelemetryManager {

    private const val PREFS_NAME = "notes_telemetry_prefs"
    private const val KEY_INSTALL_ID = "install_id"
    private const val SESSION_IDLE_RESET_MS = 15 * 60 * 1000L // 15 minutes background -> new session
    private const val HEARTBEAT_INTERVAL_MS = 45_000L

    @Volatile
    private var currentSessionId: String = UUID.randomUUID().toString()

    @Volatile
    private var sessionStartedAtMs: Long = 0L

    @Volatile
    private var accumulatedForegroundMs: Long = 0L

    @Volatile
    private var lastResumeAtMs: Long = 0L

    @Volatile
    private var lastPauseAtMs: Long = 0L

    private var heartbeatJob: Job? = null

    fun getOrCreateInstallId(context: Context): String {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val existing = prefs.getString(KEY_INSTALL_ID, null)
        if (!existing.isNullOrBlank() && existing.length >= 8) {
            return existing
        }
        val fresh = UUID.randomUUID().toString()
        prefs.edit().putString(KEY_INSTALL_ID, fresh).apply()
        return fresh
    }

    private fun resolveDeviceModel(): String {
        val manufacturer = (Build.MANUFACTURER ?: "").trim()
        val model = (Build.MODEL ?: "Android Device").trim()
        return if (model.startsWith(manufacturer, ignoreCase = true) || manufacturer.isEmpty()) {
            model
        } else {
            "${manufacturer.replaceFirstChar { it.uppercase() }} $model"
        }
    }

    private fun resolveOsVersion(): String {
        val release = Build.VERSION.RELEASE ?: ""
        return if (release.isNotBlank()) "Android $release" else "Android API ${Build.VERSION.SDK_INT}"
    }

    fun onForeground(context: Context, scope: CoroutineScope) {
        val now = System.currentTimeMillis()
        if (sessionStartedAtMs == 0L || (lastPauseAtMs > 0L && now - lastPauseAtMs > SESSION_IDLE_RESET_MS)) {
            currentSessionId = UUID.randomUUID().toString()
            sessionStartedAtMs = now
            accumulatedForegroundMs = 0L
        }
        lastResumeAtMs = now

        // Send immediate session start / resume ping + periodic heartbeats while active
        heartbeatJob?.cancel()
        heartbeatJob = scope.launch(Dispatchers.IO) {
            flushSession(context)
            while (isActive) {
                delay(HEARTBEAT_INTERVAL_MS)
                flushSession(context)
            }
        }
    }

    fun onBackground(context: Context, scope: CoroutineScope) {
        heartbeatJob?.cancel()
        heartbeatJob = null

        val now = System.currentTimeMillis()
        if (lastResumeAtMs > 0L) {
            accumulatedForegroundMs += (now - lastResumeAtMs).coerceAtLeast(0L)
            lastResumeAtMs = 0L
        }
        lastPauseAtMs = now

        scope.launch(Dispatchers.IO) {
            flushSession(context)
        }
    }

    fun onAuthChanged(context: Context, scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            flushSession(context)
        }
    }

    private suspend fun flushSession(context: Context) {
        try {
            val now = System.currentTimeMillis()
            val activeDelta = if (lastResumeAtMs > 0L) (now - lastResumeAtMs).coerceAtLeast(0L) else 0L
            val totalMs = accumulatedForegroundMs + activeDelta
            val durationSec = (totalMs / 1000L).coerceAtLeast(1L)
            val startedAt = if (sessionStartedAtMs > 0L) sessionStartedAtMs else now

            ApiClient.sendTelemetrySession(
                installId = getOrCreateInstallId(context),
                sessionId = currentSessionId,
                deviceModel = resolveDeviceModel(),
                osVersion = resolveOsVersion(),
                appVersion = BuildConfig.VERSION_NAME,
                locale = Locale.getDefault().toLanguageTag(),
                startedAt = startedAt,
                durationSec = durationSec,
                hasNote = com.example.notes.data.local.GuestStart.hasNote(context)
            )
        } catch (_: Throwable) {
            // Silent ignore — telemetry must never interfere with offline usage
        }
    }
}
