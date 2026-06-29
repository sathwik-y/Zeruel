package dev.sathwiky.zeruel.feature.reasoning.llm

/** Raw on-device text generation. Implemented by AICore (device) and a fake (tests). */
interface LlmEngine {
    val name: String
    suspend fun isAvailable(): Boolean
    suspend fun generate(prompt: String): LlmResult
}

sealed interface LlmResult {
    data class Text(val text: String) : LlmResult
    data class Unavailable(val reason: String) : LlmResult
}
