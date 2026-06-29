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
}
