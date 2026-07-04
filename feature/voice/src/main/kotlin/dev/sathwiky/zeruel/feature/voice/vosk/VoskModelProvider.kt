package dev.sathwiky.zeruel.feature.voice.vosk

import android.content.Context
import org.vosk.Model
import java.io.File

/**
 * Loads the Vosk model from the app's files dir. The model (~40 MB) is bundled and unpacked on first
 * launch; until it is present, the engines report unavailable and the app degrades to text input.
 *
 * The [Model] is loaded once and cached: a Vosk model is designed to be shared across recognizers,
 * and re-parsing ~40 MB on every wake/transcribe cycle was seconds of dead air after each utterance.
 */
class VoskModelProvider(private val context: Context) {
    val modelDir: File get() = File(context.filesDir, "vosk-model")

    @Volatile private var cached: Model? = null
    private val lock = Any()

    fun isInstalled(): Boolean = File(modelDir, "am").exists() || File(modelDir, "conf").exists()

    /** Returns the shared, cached model (loading it once). Callers must NOT close it. */
    fun load(): Model? {
        cached?.let { return it }
        if (!isInstalled()) return null
        synchronized(lock) {
            cached?.let { return it }
            return runCatching { Model(modelDir.absolutePath) }.getOrNull()?.also { cached = it }
        }
    }
}
