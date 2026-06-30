package dev.sathwiky.zeruel.feature.reasoning.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.sathwiky.zeruel.feature.reasoning.llm.AiCoreLlmEngine
import dev.sathwiky.zeruel.feature.reasoning.llm.CompositeLlmEngine
import dev.sathwiky.zeruel.feature.reasoning.llm.LlmEngine
import dev.sathwiky.zeruel.feature.reasoning.llm.MediaPipeLlmEngine
import java.io.File
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ReasoningModule {
    /**
     * Planning prefers the bundled MediaPipe model (works on any phone), then AICore/Gemini Nano
     * where the device supports it; the [dev.sathwiky.zeruel.feature.reasoning.Planner] falls back to
     * its deterministic heuristic when neither is available.
     */
    @Provides
    @Singleton
    fun llmEngine(@ApplicationContext context: Context): LlmEngine {
        val modelPath = File(context.filesDir, "llm/model.task").absolutePath
        return CompositeLlmEngine(
            listOf(
                MediaPipeLlmEngine(context, modelPath),
                AiCoreLlmEngine(context),
            ),
        )
    }
}
