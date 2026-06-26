package dev.sathwik.atlas.feature.actions.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dev.sathwik.atlas.feature.actions.driver.AppDriver
import dev.sathwik.atlas.feature.actions.driver.DriverRegistry
import dev.sathwik.atlas.feature.actions.driver.builtin.WhatsAppDriver
import dev.sathwik.atlas.feature.actions.ladder.ActionLadder
import dev.sathwik.atlas.feature.actions.service.AtlasAccessibilityService
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ActionsModule {

    @Provides
    @IntoSet
    fun whatsAppDriver(): AppDriver = WhatsAppDriver()

    @Provides
    @Singleton
    fun actionLadder(registry: DriverRegistry): ActionLadder =
        ActionLadder(registry) { AtlasAccessibilityService.instance }
}
