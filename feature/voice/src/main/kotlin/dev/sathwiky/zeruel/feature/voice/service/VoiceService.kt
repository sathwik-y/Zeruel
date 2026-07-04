package dev.sathwiky.zeruel.feature.voice.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.IBinder
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import dev.sathwiky.zeruel.feature.voice.VoicePipeline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Foreground service hosting the always-on voice pipeline (Android requires FGS for always-on mic). */
@AndroidEntryPoint
class VoiceService : Service() {

    @Inject lateinit var pipeline: VoicePipeline

    private val scope = CoroutineScope(SupervisorJob())
    private var job: Job? = null

    override fun onCreate() {
        super.onCreate()
        // A microphone FGS without RECORD_AUDIO throws at startForeground on API 34+; bail cleanly.
        if (!hasMicPermission()) {
            stopSelf()
            return
        }
        try {
            startForeground(NOTIF_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)
        } catch (t: Throwable) {
            stopSelf()
            return
        }
        // A mic/model failure inside the pipeline must degrade the service, not crash the process.
        job = scope.launch { runCatching { pipeline.run() } }
    }

    // Don't auto-restart: a background microphone FGS restart is disallowed on API 34+ and crashes.
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun hasMicPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): Notification {
        val mgr = getSystemService(NotificationManager::class.java)
        mgr.createNotificationChannel(
            NotificationChannel(CHANNEL, "Zeruel voice", NotificationManager.IMPORTANCE_LOW),
        )
        return Notification.Builder(this, CHANNEL)
            .setContentTitle("Zeruel is listening")
            .setContentText("Say \"Hey Zeruel\" to give a command.")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()
    }

    private companion object {
        const val CHANNEL = "zeruel_voice"
        const val NOTIF_ID = 1001
    }
}
