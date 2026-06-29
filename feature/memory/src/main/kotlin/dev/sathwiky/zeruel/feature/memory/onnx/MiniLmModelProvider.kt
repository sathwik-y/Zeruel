package dev.sathwiky.zeruel.feature.memory.onnx

import android.content.Context
import java.io.File

/** Locates the MiniLM ONNX model + vocab in the app's files dir (provisioned separately, not bundled). */
class MiniLmModelProvider(private val context: Context) {
    val dir: File get() = File(context.filesDir, "minilm")
    val modelFile: File get() = File(dir, "model.onnx")
    val vocabFile: File get() = File(dir, "vocab.txt")

    fun isInstalled(): Boolean = modelFile.exists() && vocabFile.exists()

    /** Reads vocab.txt into a token→id map (line number is the id), or null if absent. */
    fun loadVocab(): Map<String, Int>? {
        if (!vocabFile.exists()) return null
        return runCatching {
            vocabFile.readLines().withIndex().associate { (i, line) -> line.trim() to i }
        }.getOrNull()
    }
}
