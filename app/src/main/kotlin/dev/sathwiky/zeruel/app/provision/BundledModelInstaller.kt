package dev.sathwiky.zeruel.app.provision

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sathwiky.zeruel.core.common.io.ModelArchive
import dev.sathwiky.zeruel.feature.memory.index.MemoryIndexer
import dev.sathwiky.zeruel.feature.memory.onnx.MiniLmModelProvider
import dev.sathwiky.zeruel.feature.memory.store.MemoryStore
import dev.sathwiky.zeruel.feature.voice.vosk.VoskModelProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/**
 * Unpacks the voice + memory models bundled in `assets/models/` into the app's files dir on first
 * launch, so the user never imports anything. Idempotent: skips models already present.
 */
class BundledModelInstaller @Inject constructor(
    @ApplicationContext private val context: Context,
    private val vosk: VoskModelProvider,
    private val minilm: MiniLmModelProvider,
    private val indexer: MemoryIndexer,
    private val store: MemoryStore,
) {
    suspend fun installModels() = withContext(Dispatchers.IO) {
        if (!vosk.isInstalled()) extract("models/vosk-model.zip", vosk.modelDir)
        if (!minilm.isInstalled()) extract("models/minilm.zip", minilm.dir)
        installLlm()
    }

    /**
     * Copies the bundled on-device LLM (`assets/models/llm.task`) into the files dir so MediaPipe can
     * load it by path. Idempotent and best-effort: if the asset isn't bundled (a build without the
     * model) the copy is skipped and planning falls back to the heuristic — no crash.
     */
    private fun installLlm() {
        val dest = File(context.filesDir, "llm/model.task")
        if (dest.exists() && dest.length() > LLM_MIN_BYTES) return
        runCatching {
            dest.parentFile?.mkdirs()
            context.assets.open("models/llm.task").use { input ->
                dest.outputStream().use { output -> input.copyTo(output) }
            }
        }.onFailure { dest.delete() }
    }

    /** Index SMS once, automatically, when READ_SMS is granted and nothing is indexed yet. */
    suspend fun maybeIndexMemory() = withContext(Dispatchers.IO) {
        if (!smsGranted()) return@withContext
        if (runCatching { store.all().isNotEmpty() }.getOrDefault(true)) return@withContext
        runCatching { indexer.indexAll() }
    }

    private fun extract(asset: String, dir: File) {
        runCatching {
            dir.mkdirs()
            context.assets.open(asset).use { ModelArchive.unzipFlattened(it, dir) }
        }
    }

    private fun smsGranted(): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) ==
            PackageManager.PERMISSION_GRANTED

    private companion object {
        const val LLM_MIN_BYTES = 100_000_000L
    }
}
