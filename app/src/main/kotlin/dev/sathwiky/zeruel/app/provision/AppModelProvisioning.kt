package dev.sathwiky.zeruel.app.provision

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import dev.sathwiky.zeruel.core.common.io.ModelArchive
import dev.sathwiky.zeruel.feature.assistant.ModelProvisioning
import dev.sathwiky.zeruel.feature.memory.index.MemoryIndexer
import dev.sathwiky.zeruel.feature.memory.onnx.MiniLmModelProvider
import dev.sathwiky.zeruel.feature.voice.vosk.VoskModelProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

/** Imports user-picked model zips into the app's files dir and re-indexes memory afterwards. */
class AppModelProvisioning @Inject constructor(
    @ApplicationContext private val context: Context,
    private val vosk: VoskModelProvider,
    private val minilm: MiniLmModelProvider,
    private val indexer: MemoryIndexer,
) : ModelProvisioning {

    override fun voiceInstalled(): Boolean = vosk.isInstalled()

    override fun memoryInstalled(): Boolean = minilm.isInstalled()

    override suspend fun importVoice(uri: Uri): Boolean = importInto(uri, vosk.modelDir)

    override suspend fun importMemory(uri: Uri): Boolean = importInto(uri, minilm.dir)

    override suspend fun reindexMemory(): Int =
        runCatching { indexer.indexAll() }.getOrDefault(0)

    private suspend fun importInto(uri: Uri, target: File): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            target.mkdirs()
            context.contentResolver.openInputStream(uri)?.use { input ->
                ModelArchive.unzipFlattened(input, target)
                true
            } ?: false
        }.getOrDefault(false)
    }
}
