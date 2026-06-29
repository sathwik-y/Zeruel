package dev.sathwiky.zeruel.feature.assistant

/**
 * One-shot speech capture for the chat "tap-to-talk" mic, independent of the always-on hotword.
 * Implemented in :app over the on-device STT engine; faked in tests.
 */
interface SpeechInput {
    /** Captures one spoken utterance and returns the transcript (blank if nothing was heard). */
    suspend fun listenOnce(): String
    suspend fun isAvailable(): Boolean
}
