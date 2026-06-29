package dev.sathwiky.zeruel.feature.voice

/** Suspends until the wake word ("Hey Zeruel") is heard. */
interface HotwordDetector {
    suspend fun awaitWakeWord()
    suspend fun isAvailable(): Boolean
}
