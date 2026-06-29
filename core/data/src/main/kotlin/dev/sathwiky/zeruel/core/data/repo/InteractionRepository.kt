package dev.sathwiky.zeruel.core.data.repo

import dev.sathwiky.zeruel.core.data.dao.ExecutionDao
import dev.sathwiky.zeruel.core.data.dao.InteractionDao
import dev.sathwiky.zeruel.core.data.entity.ExecutionEntity
import dev.sathwiky.zeruel.core.data.entity.InteractionEntity
import dev.sathwiky.zeruel.core.model.Interaction
import dev.sathwiky.zeruel.core.model.Outcome
import dev.sathwiky.zeruel.core.model.TriggerType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import javax.inject.Inject

/** Persists interactions and their executed steps, and streams them back as domain models. */
class InteractionRepository @Inject constructor(
    private val interactionDao: InteractionDao,
    private val executionDao: ExecutionDao,
) {
    suspend fun record(interaction: Interaction, executions: List<ExecutionEntity> = emptyList()) {
        interactionDao.upsert(
            InteractionEntity(
                id = interaction.id,
                timestamp = parseEpoch(interaction.timestampIso),
                triggerType = interaction.triggerType.name,
                triggerSource = interaction.triggerSource,
                rawInput = interaction.rawInput,
                intent = interaction.intent,
                planJson = interaction.planJson,
                outcome = interaction.outcome.name,
            ),
        )
        if (executions.isNotEmpty()) executionDao.insertAll(executions)
    }

    fun stream(): Flow<List<Interaction>> = interactionDao.stream().map { rows ->
        rows.map {
            Interaction(
                id = it.id,
                timestampIso = Instant.ofEpochMilli(it.timestamp).toString(),
                triggerType = TriggerType.valueOf(it.triggerType),
                triggerSource = it.triggerSource,
                rawInput = it.rawInput,
                intent = it.intent,
                planJson = it.planJson,
                outcome = Outcome.valueOf(it.outcome),
            )
        }
    }

    private fun parseEpoch(iso: String): Long =
        runCatching { Instant.parse(iso).toEpochMilli() }.getOrDefault(0L)
}
