package dev.sathwiky.zeruel.app.service

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sathwiky.zeruel.feature.assistant.ServiceController
import dev.sathwiky.zeruel.feature.mcp.server.McpService
import dev.sathwiky.zeruel.feature.voice.service.VoiceService
import javax.inject.Inject

/** Starts/stops the concrete foreground services; lives in :app where every module is visible. */
class AppServiceController @Inject constructor(
    @ApplicationContext private val context: Context,
) : ServiceController {

    override fun startVoice(): Boolean {
        // A microphone foreground service without RECORD_AUDIO throws at startForeground on API 34+.
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        ContextCompat.startForegroundService(context, Intent(context, VoiceService::class.java))
        return true
    }

    override fun stopVoice() {
        context.stopService(Intent(context, VoiceService::class.java))
    }

    override fun startMcp() {
        ContextCompat.startForegroundService(context, Intent(context, McpService::class.java))
    }

    override fun stopMcp() {
        context.stopService(Intent(context, McpService::class.java))
    }
}
