package dev.sathwik.atlas.feature.learner.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.sathwik.atlas.feature.learner.MacroRecorder
import dev.sathwik.atlas.feature.learner.SuggestionEngine
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object LearnerModule {
    @Provides @Singleton
    fun suggestionEngine(): SuggestionEngine = SuggestionEngine()

    @Provides @Singleton
    fun macroRecorder(): MacroRecorder = MacroRecorder()
}
