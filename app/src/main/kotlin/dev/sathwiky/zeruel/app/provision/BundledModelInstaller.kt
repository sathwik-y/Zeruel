package dev.sathwiky.zeruel.app.provision

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sathwiky.zeruel.core.common.io.ModelArchive
import dev.sathwiky.zeruel.feature.memory.index.MemoryIndexer
import dev.sathwiky.zeruel.feature.memory.onnx.MiniLmModelProvider
import dev.sathwiky.zeruel.feature.voice.vosk.VoskModelProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Unpacks the voice + memory models bundled in `assets/models/` into the app's files dir on first
 * launch, so the user never imports anything. Idempotent: skips models already present.
 *
 * A @Singleton so the index [Mutex] is shared: the app-start path and the permission-grant callback
 * both trigger indexing, and without serialization they could run two full indexes at once.
 */
@Singleton
class BundledModelInstaller @Inject constructor(
    @ApplicationContext private val context: Context,
    private val vosk: VoskModelProvider,
    private val minilm: MiniLmModelProvider,
    private val indexer: MemoryIndexer,
) {
    private val indexMutex = Mutex()
    private val prefs by lazy { context.getSharedPreferences("zeruel_provision", Context.MODE_PRIVATE) }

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

    /**
     * Index SMS once, automatically, when READ_SMS is granted. Guarded by a persisted completion
     * flag (not "is the table non-empty?") so an index interrupted part-way — process death, the
     * activity being recreated — retries on the next launch instead of being stranded half-done.
     */
    suspend fun maybeIndexMemory() = withContext(Dispatchers.IO) {
        if (!smsGranted()) return@withContext
        if (prefs.getBoolean(KEY_SMS_INDEXED, false)) return@withContext
        indexMutex.withLock {
            if (prefs.getBoolean(KEY_SMS_INDEXED, false)) return@withLock
            runCatching { indexer.indexAll() }
                .onSuccess { prefs.edit().putBoolean(KEY_SMS_INDEXED, true).apply() }
        }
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
        const val KEY_SMS_INDEXED = "sms_indexed_v1"
    }
}
