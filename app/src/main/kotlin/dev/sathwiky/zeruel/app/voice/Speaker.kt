package dev.sathwiky.zeruel.app.voice

import android.content.Context
import android.speech.tts.TextToSpeech
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.delay
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/** Speaks the assistant's reply aloud. On-device only; no audio leaves the phone. */
interface Speaker {
    suspend fun speak(text: String)
    fun shutdown()
}

/** [Speaker] backed by Android's on-device [TextToSpeech]. Device-only (compile-verified here). */
@Singleton
class AndroidSpeaker @Inject constructor(
    @ApplicationContext context: Context,
) : Speaker {

    @Volatile private var ready = false
    private val tts: TextToSpeech = TextToSpeech(context, ::onInit)

    private fun onInit(status: Int) {
        if (status == TextToSpeech.SUCCESS) {
            runCatching { tts.language = Locale.getDefault() }
            ready = true
        }
    }

    override suspend fun speak(text: String) {
        if (text.isBlank()) return
        var waited = 0L
        while (!ready && waited < READY_TIMEOUT_MS) {
            delay(POLL_MS)
            waited += POLL_MS
        }
        if (ready) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "zeruel-reply")
    }

    override fun shutdown() {
        runCatching { tts.stop() }
        runCatching { tts.shutdown() }
    }

    private companion object {
        const val READY_TIMEOUT_MS = 3_000L
        const val POLL_MS = 50L
    }
}
