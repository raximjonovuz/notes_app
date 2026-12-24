package com.example.notes.ui.components

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.NotificationManagerCompat
import com.example.notes.ui.i18n.appStrings

/**
 * Asks for permission to show notifications at the moment they are needed
 * (a reminder was just set). If the user refuses, or had refused before,
 * says plainly that the reminder will not appear and offers the settings.
 */
@Composable
fun rememberNotificationRequest(): () -> Unit {
    val context = LocalContext.current
    val s = appStrings()
    var showBlocked by remember { mutableStateOf(false) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (!granted) showBlocked = true
    }

    if (showBlocked) {
        AlertDialog(
            onDismissRequest = { showBlocked = false },
            title = { Text(s.notificationsBlockedTitle) },
            text = { Text(s.notificationsBlockedBody) },
            confirmButton = {
                TextButton(onClick = {
                    showBlocked = false
                    runCatching {
                        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                                .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                        } else {
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.parse("package:${context.packageName}")
                            )
                        }
                        context.startActivity(intent)
                    }
                }) { Text(s.openSettings) }
            },
            dismissButton = { TextButton(onClick = { showBlocked = false }) { Text(s.cancel) } }
        )
    }

    return {
        when {
            NotificationManagerCompat.from(context).areNotificationsEnabled() -> Unit
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU ->
                launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
            else -> showBlocked = true
        }
    }
}
