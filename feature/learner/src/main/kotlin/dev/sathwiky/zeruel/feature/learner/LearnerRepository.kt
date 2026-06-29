package dev.sathwiky.zeruel.feature.learner

import dev.sathwiky.zeruel.core.data.dao.LearnerSuggestionDao
import dev.sathwiky.zeruel.core.data.entity.LearnerSuggestionEntity
import dev.sathwiky.zeruel.core.model.LearnerSuggestion
import dev.sathwiky.zeruel.core.model.SuggestionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

/** Persists learner suggestions and streams the pending ones back as domain models. */
class LearnerRepository @Inject constructor(
    private val dao: LearnerSuggestionDao,
) {
    suspend fun save(suggestions: List<LearnerSuggestion>) {
        suggestions.forEach { s ->
            dao.upsert(
                LearnerSuggestionEntity(
                    id = s.id,
                    suggestionType = s.suggestionType.name,
                    rationale = s.rationale,
                    evidenceInteractionIds = s.evidenceInteractionIds.joinToString(","),
                    proposedChangeJson = s.proposedChangeJson,
                    status = s.status,
                ),
            )
        }
    }

    suspend fun updateStatus(id: String, status: String) = dao.updateStatus(id, status)

    fun pending(): Flow<List<LearnerSuggestion>> = dao.pending().map { rows ->
        rows.map {
            LearnerSuggestion(
                id = it.id,
                suggestionType = SuggestionType.valueOf(it.suggestionType),
                rationale = it.rationale,
                evidenceInteractionIds = it.evidenceInteractionIds.split(",").filter { id -> id.isNotEmpty() },
                proposedChangeJson = it.proposedChangeJson,
                status = it.status,
            )
        }
    }
}
