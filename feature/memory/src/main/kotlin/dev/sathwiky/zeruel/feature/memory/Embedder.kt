package dev.sathwiky.zeruel.feature.memory

/** Turns text into a fixed-length L2-normalized embedding. Degrades to null when unavailable. */
interface Embedder {
    val dimension: Int

    suspend fun isAvailable(): Boolean

    /** L2-normalized embedding of [text], or null if the model is not installed. */
    suspend fun embed(text: String): FloatArray?
}
