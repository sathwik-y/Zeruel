package dev.sathwiky.zeruel.app.service

import android.content.Context
import android.content.Intent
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

    override fun startVoice() {
        ContextCompat.startForegroundService(context, Intent(context, VoiceService::class.java))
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
