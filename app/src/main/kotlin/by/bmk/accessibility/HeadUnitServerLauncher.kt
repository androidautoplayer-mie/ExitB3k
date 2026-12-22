package by.bmk.accessibility

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.core.app.NotificationCompat

/**
 * Manual guide for Android Auto's head-unit-server switch.
 *
 * Accessibility automation was removed in this build: it was the reason
 * banking apps flagged ExitB3k and why Android 13+ treated the app as a
 * "restricted setting". Opening Android Auto's own Settings screen is still
 * allowed, but tapping the switch is left to the user. That is a one-time
 * setup step; after the server is started it stays up for the session.
 */
object HeadUnitServerLauncher {

    private const val ANDROID_AUTO_PACKAGE = "com.google.android.projection.gearhead"
    private const val CHANNEL_ID = "aa_manual_open"
    private const val NOTIFICATION_ID = 3

    /** Called from the phone UI and from CarSession when auto-start is enabled. */
    fun start(context: Context) = guide(context, recovering = false)

    /** Kept as the recovery entry point; now also just guides the user. */
    fun recover(context: Context) = guide(context, recovering = true)

    /** True when AA's developer-mode head unit server is already bound on 5277. */
    fun isServerListening(): Boolean = runCatching {
        java.net.ServerSocket(5277, 1, java.net.InetAddress.getByName("127.0.0.1")).close()
        false
    }.getOrElse { it is java.net.BindException }

    private fun guide(context: Context, recovering: Boolean) {
        val message = if (recovering) {
            "Android Auto server needs attention. If AA Settings shows 'Stop head unit server', tap it first, then tap 'Start head unit server'."
        } else {
            "One-time setup: in Android Auto Settings, tap Version 10 times, then use the ⋮ menu and tap 'Start head unit server'."
        }
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        if (!launchAndroidAutoSettings(context)) notifyOpenAndroidAutoManually(context)
    }

    /**
     * CONFIRMED order from the decompiled reference app: a dedicated settings
     * deep-link first, then an explicit settings activity, then the generic
     * launcher, then app-info as the last fallback.
     */
    private fun launchAndroidAutoSettings(context: Context): Boolean {
        val candidates = listOf(
            Intent("com.google.android.projection.gearhead.SETTINGS").setPackage(ANDROID_AUTO_PACKAGE),
            Intent().setClassName(
                ANDROID_AUTO_PACKAGE,
                "com.google.android.projection.gearhead.companion.settings.DefaultSettingsActivity",
            ),
            context.packageManager.getLaunchIntentForPackage(ANDROID_AUTO_PACKAGE),
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$ANDROID_AUTO_PACKAGE")),
        )
        for (intent in candidates) {
            if (intent == null) continue
            val result = runCatching {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
            if (result.isSuccess) return true
        }
        return false
    }

    /** Fallback notification when AA Settings cannot be opened directly. */
    fun notifyOpenAndroidAutoManually(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Android Auto", NotificationManager.IMPORTANCE_HIGH)
            )
        }
        val openAa = context.packageManager.getLaunchIntentForPackage(ANDROID_AUTO_PACKAGE)
            ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        val contentIntent = openAa?.let {
            PendingIntent.getActivity(context, 0, it, PendingIntent.FLAG_IMMUTABLE)
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(by.bmk.R.drawable.ic_tile_android_auto)
            .setContentTitle("Android Auto setup needed")
            .setContentText("Open AA Settings > Version x10 > ⋮ > Start head unit server")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .apply { if (contentIntent != null) setContentIntent(contentIntent) }
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }
}
