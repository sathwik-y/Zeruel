package dev.sathwiky.zeruel.app.di

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.sathwiky.zeruel.app.trust.AppSkillTrustSource
import dev.sathwiky.zeruel.app.provision.AppModelProvisioning
import dev.sathwiky.zeruel.app.service.AppServiceController
import dev.sathwiky.zeruel.app.voice.AndroidSpeaker
import dev.sathwiky.zeruel.app.voice.AppSpeechInput
import dev.sathwiky.zeruel.app.voice.Speaker
import dev.sathwiky.zeruel.core.model.trust.SkillTrustSource
import dev.sathwiky.zeruel.feature.assistant.ModelProvisioning
import dev.sathwiky.zeruel.feature.assistant.ServiceController
import dev.sathwiky.zeruel.feature.assistant.SpeechInput
import javax.inject.Singleton

/** Binds app-level adapters for ports defined in feature/core modules (composition wiring). */
@Module
@InstallIn(SingletonComponent::class)
abstract class AppWiringModule {

    @Binds
    @Singleton
    abstract fun skillTrustSource(impl: AppSkillTrustSource): SkillTrustSource

    @Binds
    @Singleton
    abstract fun speaker(impl: AndroidSpeaker): Speaker

    @Binds
    @Singleton
    abstract fun speechInput(impl: AppSpeechInput): SpeechInput

    @Binds
    @Singleton
    abstract fun modelProvisioning(impl: AppModelProvisioning): ModelProvisioning

    @Binds
    @Singleton
    abstract fun serviceController(impl: AppServiceController): ServiceController
}
