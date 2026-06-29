package dev.sathwiky.zeruel.core.model

import kotlinx.serialization.Serializable

/** A registered app driver / skill. */
@Serializable
data class SkillRecord(
    val id: String,
    val packageName: String,
    val displayName: String,
    val version: String,
    val source: SkillSource,
    val trustLevel: TrustLevel,
    val enabled: Boolean,
    val healthScore: Float,
    val manifestJson: String,
)

/** One indexed item of personal data in the memory layer. */
@Serializable
data class MemoryEntry(
    val id: String,
    val source: MemorySource,
    val externalId: String,
    val subject: String,
    val content: String,
    val metadataJson: String,
    val indexedAtIso: String,
    val retentionExpiresAtIso: String?,
)

/** A registered MCP client allowed to drive the phone. */
@Serializable
data class McpClient(
    val id: String,
    val name: String,
    val createdAtIso: String,
    val lastUsedAtIso: String?,
    val permissionsJson: String,
)

/** A learner-proposed improvement awaiting user review. */
@Serializable
data class LearnerSuggestion(
    val id: String,
    val suggestionType: SuggestionType,
    val rationale: String,
    val evidenceInteractionIds: List<String>,
    val proposedChangeJson: String,
    val status: String,
)
