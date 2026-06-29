package dev.sathwiky.zeruel.feature.voice

import kotlinx.coroutines.awaitCancellation

class FakeHotword(private var fires: Int = 1) : HotwordDetector {
    override suspend fun awaitWakeWord() {
        if (fires-- > 0) return else awaitCancellation()
    }
    override suspend fun isAvailable() = true
}

class FakeStt(private val text: String) : SttEngine {
    override suspend fun transcribe() = text
    override suspend fun isAvailable() = true
}
