package dev.sathwiky.zeruel.feature.voice.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.IBinder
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
        startForeground(
            NOTIF_ID,
            buildNotification(),
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE,
        )
        job = scope.launch { pipeline.run() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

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
