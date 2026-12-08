package com.agrim.arthur

import android.Manifest
import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

// Android 11+ blocks microphone services from starting at boot, so there we post a
// "Tap to start" notification instead. On older versions Arthur starts by itself.
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED) return
        if (ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) return

        if (Build.VERSION.SDK_INT >= 30) {
            ArthurService.ensureChannel(ctx)
            val open = PendingIntent.getActivity(
                ctx, 2,
                Intent(ctx, MainActivity::class.java).putExtra("autostart", true),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
            )
            val n = Notification.Builder(ctx, ArthurService.CHANNEL)
                .setContentTitle("Arthur is off")
                .setContentText("Tap to start listening for “Hey Arthur”")
                .setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentIntent(open)
                .setAutoCancel(true)
                .build()
            ctx.getSystemService(NotificationManager::class.java).notify(2, n)
        } else {
            ctx.startForegroundService(Intent(ctx, ArthurService::class.java))
        }
    }
}
