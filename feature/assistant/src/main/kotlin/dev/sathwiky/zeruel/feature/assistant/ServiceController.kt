package dev.sathwiky.zeruel.feature.assistant

/** Starts/stops the foreground services (always-on voice mic, MCP LAN server). Implemented in :app. */
interface ServiceController {
    /** Starts the voice service; returns false (without starting) if the mic permission is missing. */
    fun startVoice(): Boolean
    fun stopVoice()
    fun startMcp()
    fun stopMcp()
}
