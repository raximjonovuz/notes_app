package com.example.notes.notification

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.notes.BuildConfig
import com.example.notes.R
import com.example.notes.util.Logger
import com.google.android.play.core.appupdate.AppUpdateManagerFactory
import com.google.android.play.core.install.model.UpdateAvailability

/**
 * Checks Google Play's official In-App Updates API and posts a single,
 * non-spammy notification once per new release when an update is available.
 * Tapping the notification opens the app's official Google Play listing.
 */
object AppUpdateNotifier {

    private const val TAG = "AppUpdateNotifier"
    private const val PREFS = "smartnotes_app_update_prefs"
    private const val KEY_LAST_NOTIFIED_VERSION = "last_notified_version_code"
    private const val CHANNEL_ID = "smartnotes_app_updates"
    private const val NOTIFICATION_ID = 4001

    fun checkAndNotifyIfAvailable(context: Context) {
        try {
            val manager = AppUpdateManagerFactory.create(context.applicationContext)
            manager.appUpdateInfo.addOnSuccessListener { info ->
                if (info.updateAvailability() == UpdateAvailability.UPDATE_AVAILABLE) {
                    notifyIfNewVersion(context.applicationContext, info.availableVersionCode())
                }
            }
        } catch (t: Throwable) {
            Logger.d(TAG, "Update check skipped: ${t.message}")
        }
    }

    fun notifyIfNewVersion(context: Context, availableVersionCode: Int) {
        if (availableVersionCode <= BuildConfig.VERSION_CODE) return

        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val lastNotified = prefs.getInt(KEY_LAST_NOTIFIED_VERSION, 0)
        if (lastNotified >= availableVersionCode) return

        val manager = NotificationManagerCompat.from(context)
        if (!manager.areNotificationsEnabled()) return

        ensureChannel(context)

        val playStoreIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("https://play.google.com/store/apps/details?id=${context.packageName}")
        ).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            playStoreIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Ilovaning yangi versiyasi mavjud")
            .setContentText("SmartNotes yangilandi — yangi imkoniyatlar uchun Google Play orqali yangilang.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "SmartNotes yangilandi — yangi imkoniyatlar va tuzatishlar uchun Google Play orqali yangilang."
                )
            )
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            manager.notify(NOTIFICATION_ID, notification)
            prefs.edit().putInt(KEY_LAST_NOTIFIED_VERSION, availableVersionCode).apply()
            Logger.d(TAG, "Posted app-update notification for versionCode=$availableVersionCode")
        } catch (e: SecurityException) {
            Logger.w(TAG, "Missing notification permission: ${e.message}")
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Ilova yangilanishlari",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "SmartNotes yangi versiyasi chiqqanda xabar beradi"
            }
            nm.createNotificationChannel(channel)
        }
    }
}
