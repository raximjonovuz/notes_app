package com.example.notes.ui.folders

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.withResumed
import com.example.notes.ui.i18n.appStrings
import com.example.notes.util.FolderLock

/**
 * Asks for the fingerprint, face or code of the phone itself, then runs the
 * given action. The app never sees or stores any of them.
 */
@Composable
fun rememberUnlock(): (onOpen: () -> Unit) -> Unit {
    val context = LocalContext.current
    val s = appStrings().actions.folders
    var waiting by remember { mutableStateOf<(() -> Unit)?>(null) }
    fun opened() {
        FolderLock.unlock()
        waiting?.invoke()
        waiting = null
    }
    val codeScreen = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        if (it.resultCode == Activity.RESULT_OK) opened() else waiting = null
    }
    return { onOpen ->
        val keyguard = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (FolderLock.unlocked.value) {
            onOpen()
        } else if (!keyguard.isDeviceSecure) {
            Toast.makeText(context, s.needsScreenLock, Toast.LENGTH_LONG).show()
        } else {
            waiting = onOpen
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                BiometricPrompt.Builder(context)
                    .setTitle(s.unlockTitle)
                    .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
                    .build()
                    .authenticate(
                        CancellationSignal(),
                        context.mainExecutor,
                        object : BiometricPrompt.AuthenticationCallback() {
                            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) = opened()
                        }
                    )
            } else {
                // Older Android: the system's own code screen, with the fingerprint on it where there is one.
                @Suppress("DEPRECATION")
                keyguard.createConfirmDeviceCredentialIntent(s.unlockTitle, null)?.let(codeScreen::launch)
            }
        }
    }
}

/**
 * Shows [content] only while it may be seen. [locked] is null until it is known.
 * Once shown, the content stays alive under the lock, so that a chosen picture
 * or unsaved text is not lost when the app was left for long.
 */
@Composable
fun LockGate(locked: Boolean?, onLeave: () -> Unit, content: @Composable () -> Unit) {
    val unlocked by FolderLock.unlocked.collectAsStateWithLifecycle()
    var shown by remember { mutableStateOf(false) }
    if (locked == null && !shown) return
    val closed = locked == true && !unlocked
    if (!closed) SideEffect { shown = true }

    if (locked == true) SecureWindow()
    if (shown || !closed) {
        Box(Modifier.fillMaxSize().drawWithContent { if (!closed) drawContent() }) { content() }
    }
    if (closed) {
        val unlock = rememberUnlock()
        val lifecycle = LocalLifecycleOwner.current.lifecycle
        LaunchedEffect(Unit) { lifecycle.withResumed { unlock {} } }
        // A window of its own, to be above the menus and pictures that were open.
        Dialog(
            onDismissRequest = onLeave,
            properties = DialogProperties(
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false
            )
        ) {
            LockScreen(onUnlock = { unlock {} }, onLeave = onLeave)
        }
    }
}

@Composable
private fun LockScreen(onUnlock: () -> Unit, onLeave: () -> Unit) {
    val s = appStrings()
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                Icons.Filled.Lock,
                contentDescription = null,
                modifier = Modifier.size(56.dp),
                tint = MaterialTheme.colorScheme.primary
            )
            Spacer(Modifier.height(20.dp))
            Text(s.actions.folders.closedTitle, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Spacer(Modifier.height(8.dp))
            Text(
                s.actions.folders.closedText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            Button(onClick = onUnlock) { Text(s.actions.folders.open) }
            TextButton(onClick = onLeave) { Text(s.actions.folders.leave) }
        }
    }
}

/** Two screens can be secret at once while one slides over the other. */
private var secretScreens = 0

/** No screenshots, and nothing readable among the recent apps. */
@Composable
private fun SecureWindow() {
    val window = LocalActivity.current?.window ?: return
    DisposableEffect(window) {
        if (secretScreens++ == 0) window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { if (--secretScreens == 0) window.clearFlags(WindowManager.LayoutParams.FLAG_SECURE) }
    }
}
