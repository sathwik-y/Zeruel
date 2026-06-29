package dev.sathwiky.zeruel.feature.assistant

/** Starts/stops the foreground services (always-on voice mic, MCP LAN server). Implemented in :app. */
interface ServiceController {
    fun startVoice()
    fun stopVoice()
    fun startMcp()
    fun stopMcp()
}
