package dev.sathwiky.zeruel.feature.voice

import kotlinx.coroutines.currentCoroutineContext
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

    private val _transcripts = MutableSharedFlow<String>(replay = 1, extraBufferCapacity = 8)
    val transcripts: SharedFlow<String> = _transcripts.asSharedFlow()

    suspend fun run() {
        try {
            while (currentCoroutineContext().isActive) {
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
}
