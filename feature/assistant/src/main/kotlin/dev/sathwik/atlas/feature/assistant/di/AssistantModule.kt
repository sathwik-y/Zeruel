package dev.sathwik.atlas.feature.assistant.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.sathwik.atlas.core.data.repo.LedgerRepository
import dev.sathwik.atlas.feature.actions.driver.DriverRegistry
import dev.sathwik.atlas.feature.actions.ladder.ActionLadder
import dev.sathwik.atlas.feature.assistant.AssistantEngine
import dev.sathwik.atlas.feature.assistant.orchestrator.AtlasOrchestrator
import dev.sathwik.atlas.feature.memory.search.MemorySearchEngine
import dev.sathwik.atlas.feature.memory.store.MemoryStore
import dev.sathwik.atlas.feature.reasoning.Planner
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AssistantModule {

    @Provides
    @Singleton
    fun orchestrator(
        planner: Planner,
        registry: DriverRegistry,
        actionLadder: ActionLadder,
        ledger: LedgerRepository,
        store: MemoryStore,
        searchEngine: MemorySearchEngine,
    ): AtlasOrchestrator = AtlasOrchestrator(planner, registry, actionLadder, ledger) { query ->
        searchEngine.search(query, store.all(), topK = 3).map { it.content }
    }

    @Provides
    @Singleton
    fun assistantEngine(orchestrator: AtlasOrchestrator): AssistantEngine = orchestrator
}
