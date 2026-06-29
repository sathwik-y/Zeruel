package dev.sathwiky.zeruel.feature.voice.vosk

import android.content.Context
import org.vosk.Model
import java.io.File

/**
 * Loads the Vosk model from the app's files dir. The model (~50 MB) is provisioned separately and
 * not bundled in the repo; until it is present, the engines report unavailable and the app degrades
 * to text input.
 */
class VoskModelProvider(private val context: Context) {
    val modelDir: File get() = File(context.filesDir, "vosk-model")

    fun isInstalled(): Boolean = File(modelDir, "am").exists() || File(modelDir, "conf").exists()

    fun load(): Model? =
        if (isInstalled()) runCatching { Model(modelDir.absolutePath) }.getOrNull() else null
}
