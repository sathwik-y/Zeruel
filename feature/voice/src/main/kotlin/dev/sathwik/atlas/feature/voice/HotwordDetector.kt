package dev.sathwik.atlas.feature.voice

/** Suspends until the wake word ("Hey Atlas") is heard. */
interface HotwordDetector {
    suspend fun awaitWakeWord()
    suspend fun isAvailable(): Boolean
}
