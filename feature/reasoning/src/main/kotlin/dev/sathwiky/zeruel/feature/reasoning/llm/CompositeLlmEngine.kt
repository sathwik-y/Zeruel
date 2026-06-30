package dev.sathwiky.zeruel.feature.reasoning.llm

/**
 * Tries each engine in order and returns the first usable result, so the bundled MediaPipe model is
 * preferred, AICore/Gemini Nano is used where available, and anything else degrades to the
 * deterministic heuristic in the [dev.sathwiky.zeruel.feature.reasoning.Planner]. Purely a router —
 * holds no model itself.
 */
class CompositeLlmEngine(private val engines: List<LlmEngine>) : LlmEngine {

    @Volatile private var lastUsed: String = engines.firstOrNull()?.name ?: "none"

    /** Reflects the engine that produced the last successful generation (used as the plan source). */
    override val name: String get() = lastUsed

    override suspend fun isAvailable(): Boolean = engines.any { it.isAvailable() }

    override suspend fun generate(prompt: String): LlmResult {
        var lastReason = "no engine available"
        for (engine in engines) {
            if (!engine.isAvailable()) continue
            when (val result = engine.generate(prompt)) {
                is LlmResult.Text -> {
                    lastUsed = engine.name
                    return result
                }
                is LlmResult.Unavailable -> lastReason = result.reason
            }
        }
        return LlmResult.Unavailable(lastReason)
    }
}
