package dev.sathwiky.zeruel.app.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.sathwiky.zeruel.app.voice.Speaker
import dev.sathwiky.zeruel.app.voice.VoiceAssistantBridge
import dev.sathwiky.zeruel.feature.assistant.AssistantEngine
import dev.sathwiky.zeruel.feature.voice.VoicePipeline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import javax.inject.Singleton

/** App-lifetime coroutine scope + the voice→assistant bridge that runs over it. */
@Module
@InstallIn(SingletonComponent::class)
object AppVoiceModule {

    @Provides
    @Singleton
    fun appScope(): CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    @Provides
    @Singleton
    fun voiceBridge(
        pipeline: VoicePipeline,
        engine: AssistantEngine,
        speaker: Speaker,
    ): VoiceAssistantBridge = VoiceAssistantBridge(pipeline.transcripts, engine, speaker)
}
