package dev.sathwiky.zeruel.feature.voice

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive

/** Listens for the wake word, transcribes the following utterance, emits it, and repeats. */
class VoicePipeline(
    private val hotword: HotwordDetector,
    private val stt: SttEngine,
) {
    private val _state = MutableStateFlow(VoiceState.IDLE)
    val state: StateFlow<VoiceState> = _state.asStateFlow()

    // replay = 0: a transcript is a one-shot command; a late/restarted collector must not replay
    // (and re-execute) the previous utterance.
    private val _transcripts = MutableSharedFlow<String>(replay = 0, extraBufferCapacity = 8)
    val transcripts: SharedFlow<String> = _transcripts.asSharedFlow()

    suspend fun run() {
        try {
            while (currentCoroutineContext().isActive) {
                // If the model isn't ready, awaitWakeWord returns immediately; sleep instead of
                // spinning a CPU core (e.g. toggled on before the bundled model finished unpacking).
                if (!hotword.isAvailable()) {
                    _state.value = VoiceState.IDLE
                    delay(MODEL_WAIT_MS)
                    continue
                }
                _state.value = VoiceState.LISTENING_FOR_HOTWORD
                hotword.awaitWakeWord()
                _state.value = VoiceState.TRANSCRIBING
                val text = stt.transcribe()
                if (text.isNotBlank()) _transcripts.emit(text)
            }
        } finally {
            _state.value = VoiceState.IDLE
        }
    }

    private companion object {
        const val MODEL_WAIT_MS = 3_000L
    }
}
