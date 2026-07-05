package dev.sathwiky.zeruel.core.data.entity

import androidx.room.Entity
import androidx.room.Fts4
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "interactions")
data class InteractionEntity(
    @PrimaryKey val id: String,
    val timestamp: Long,
    val triggerType: String,
    val triggerSource: String,
    val rawInput: String,
    val intent: String,
    val planJson: String,
    val outcome: String,
)

@Entity(
    tableName = "executions",
    indices = [Index("interactionId")],
)
data class ExecutionEntity(
    @PrimaryKey val id: String,
    val interactionId: String,
    val stepIndex: Int,
    val skillName: String,
    val actionName: String,
    val paramsJson: String,
    val tierUsed: String,
    val result: String,
    val durationMs: Long,
    val errorLog: String?,
    val screenshotPath: String?,
)

@Entity(tableName = "skills")
data class SkillEntity(
    @PrimaryKey val id: String,
    val packageName: String,
    val displayName: String,
    val version: String,
    val source: String,
    val trustLevel: String,
    val enabled: Boolean,
    val healthScore: Float,
    val manifestJson: String,
)

@Entity(
    tableName = "memory_entries",
    indices = [Index("source"), Index(value = ["source", "externalId"], unique = true)],
)
data class MemoryEntryEntity(
    @PrimaryKey val id: String,
    val source: String,
    val externalId: String,
    val subject: String,
    val content: String,
    val metadataJson: String,
    val embedding: ByteArray?,
    val indexedAt: Long,
    val retentionExpiresAt: Long?,
    /** The source item's own timestamp (e.g. when the SMS was sent/received), not the index time. */
    val sourceTimestamp: Long = 0L,
) {
    override fun equals(other: Any?): Boolean =
        this === other || (other is MemoryEntryEntity && other.id == id)

    override fun hashCode(): Int = id.hashCode()
}

@Entity(
    tableName = "audit_chain",
    indices = [Index("linkedInteractionId")],
)
data class AuditChainEntity(
    @PrimaryKey val id: String,
    val linkedInteractionId: String?,
    val prevHash: String,
    val entryHash: String,
    val entryData: String,
    val createdAt: Long,
)

@Entity(tableName = "mcp_clients")
data class McpClientEntity(
    @PrimaryKey val id: String,
    val name: String,
    val apiKeyHash: String,
    val createdAt: Long,
    val lastUsedAt: Long?,
    val permissionsJson: String,
)

@Entity(tableName = "learner_suggestions")
data class LearnerSuggestionEntity(
    @PrimaryKey val id: String,
    val suggestionType: String,
    val rationale: String,
    val evidenceInteractionIds: String,
    val proposedChangeJson: String,
    val status: String,
)

/** External-content FTS4 mirror of memory_entries for keyword search (shares rowid). */
@Fts4(contentEntity = MemoryEntryEntity::class)
@Entity(tableName = "memory_fts")
data class MemoryFtsEntity(
    val subject: String,
    val content: String,
)
