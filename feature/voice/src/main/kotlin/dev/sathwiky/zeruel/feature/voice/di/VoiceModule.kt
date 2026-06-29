package dev.sathwiky.zeruel.feature.voice.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.sathwiky.zeruel.feature.voice.HotwordDetector
import dev.sathwiky.zeruel.feature.voice.SttEngine
import dev.sathwiky.zeruel.feature.voice.VoicePipeline
import dev.sathwiky.zeruel.feature.voice.vosk.VoskHotwordDetector
import dev.sathwiky.zeruel.feature.voice.vosk.VoskModelProvider
import dev.sathwiky.zeruel.feature.voice.vosk.VoskSttEngine
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object VoiceModule {

    @Provides
    @Singleton
    fun modelProvider(@ApplicationContext context: Context): VoskModelProvider =
        VoskModelProvider(context)

    @Provides
    @Singleton
    fun hotword(provider: VoskModelProvider): HotwordDetector = VoskHotwordDetector(provider)

    @Provides
    @Singleton
    fun stt(provider: VoskModelProvider): SttEngine = VoskSttEngine(provider)

    @Provides
    @Singleton
    fun pipeline(hotword: HotwordDetector, stt: SttEngine): VoicePipeline = VoicePipeline(hotword, stt)
}
