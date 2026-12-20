package com.example.notes.notification

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.core.app.NotificationCompat
import com.example.notes.R

/**
 * Shared branding for every notification the app posts.
 *
 * The status-bar small icon must be a monochrome silhouette (Android paints it
 * white/grey); a full-colour launcher bitmap there renders as a tiny blob.
 * The real app logo goes in as the large icon, shown inside the shade.
 */
object NotificationIcons {

    private const val BRAND_COLOR = 0xFF06332D.toInt()

    fun apply(context: Context, builder: NotificationCompat.Builder): NotificationCompat.Builder {
        builder
            .setSmallIcon(R.drawable.ic_stat_notes)
            .setColor(BRAND_COLOR)
        largeIcon(context)?.let { builder.setLargeIcon(it) }
        return builder
    }

    private fun largeIcon(context: Context): Bitmap? = try {
        val opts = BitmapFactory.Options().apply { inSampleSize = 4 } // 1024px -> 256px
        BitmapFactory.decodeResource(context.resources, R.drawable.logo_dark, opts)
    } catch (_: Throwable) {
        null
    }
}
