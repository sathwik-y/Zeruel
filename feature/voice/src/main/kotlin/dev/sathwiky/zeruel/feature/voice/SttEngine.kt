package dev.sathwiky.zeruel.feature.voice

/** Captures one spoken utterance and returns the transcript (blank if nothing recognised). */
interface SttEngine {
    suspend fun transcribe(): String
    suspend fun isAvailable(): Boolean
}
