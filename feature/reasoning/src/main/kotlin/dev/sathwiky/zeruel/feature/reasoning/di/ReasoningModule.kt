package dev.sathwiky.zeruel.feature.reasoning.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.sathwiky.zeruel.feature.reasoning.llm.AiCoreLlmEngine
import dev.sathwiky.zeruel.feature.reasoning.llm.LlmEngine
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ReasoningModule {
    @Provides
    @Singleton
    fun llmEngine(@ApplicationContext context: Context): LlmEngine = AiCoreLlmEngine(context)
}
