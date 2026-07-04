package dev.sathwiky.zeruel.feature.assistant.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dev.sathwiky.zeruel.core.data.repo.LedgerRepository
import dev.sathwiky.zeruel.core.model.trust.SkillTrustSource
import dev.sathwiky.zeruel.feature.actions.driver.DriverRegistry
import dev.sathwiky.zeruel.feature.actions.ladder.ActionLadder
import dev.sathwiky.zeruel.feature.assistant.AssistantEngine
import dev.sathwiky.zeruel.feature.assistant.orchestrator.ZeruelOrchestrator
import dev.sathwiky.zeruel.feature.memory.search.MemorySearchEngine
import dev.sathwiky.zeruel.feature.memory.store.MemoryStore
import dev.sathwiky.zeruel.feature.reasoning.Planner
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
        trustSource: SkillTrustSource,
        store: MemoryStore,
        searchEngine: MemorySearchEngine,
    ): ZeruelOrchestrator = ZeruelOrchestrator(planner, registry, actionLadder, ledger, trustSource) { query ->
        // Only inject genuinely relevant memory into the planner prompt. Below the threshold every
        // command would pull three arbitrary private SMS into the prompt — noise for the small model
        // and an unnecessary prompt-injection surface.
        searchEngine.search(query, store.all(), topK = 3)
            .filter { it.score >= MEMORY_SNIPPET_THRESHOLD }
            .map { it.content }
    }

    @Provides
    @Singleton
    fun assistantEngine(orchestrator: ZeruelOrchestrator): AssistantEngine = orchestrator

    /** Minimum fused relevance score for a memory snippet to be worth putting in the prompt. */
    private const val MEMORY_SNIPPET_THRESHOLD = 0.5
}
