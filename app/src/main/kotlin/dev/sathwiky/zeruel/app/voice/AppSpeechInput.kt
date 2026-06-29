package dev.sathwiky.zeruel.app.voice

import dev.sathwiky.zeruel.feature.assistant.SpeechInput
import dev.sathwiky.zeruel.feature.voice.SttEngine
import javax.inject.Inject

/** Tap-to-talk speech input backed by the on-device Vosk STT engine. */
class AppSpeechInput @Inject constructor(
    private val stt: SttEngine,
) : SpeechInput {
    override suspend fun listenOnce(): String = stt.transcribe()
    override suspend fun isAvailable(): Boolean = stt.isAvailable()
}
