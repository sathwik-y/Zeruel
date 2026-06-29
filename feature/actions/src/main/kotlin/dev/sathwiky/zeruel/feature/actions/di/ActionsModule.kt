package dev.sathwiky.zeruel.feature.actions.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dev.sathwiky.zeruel.feature.actions.driver.AppDriver
import dev.sathwiky.zeruel.feature.actions.driver.DriverRegistry
import dev.sathwiky.zeruel.feature.actions.driver.builtin.WhatsAppDriver
import dev.sathwiky.zeruel.feature.actions.ladder.ActionLadder
import dev.sathwiky.zeruel.feature.actions.ladder.AppFunctionsAdapter
import dev.sathwiky.zeruel.feature.actions.ladder.VisionAdapter
import dev.sathwiky.zeruel.feature.actions.service.ZeruelAccessibilityService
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
        ActionLadder(
            registry = registry,
            controllerProvider = { ZeruelAccessibilityService.instance },
            tier1 = AppFunctionsAdapter(),
            tier3 = VisionAdapter(),
        )
}
