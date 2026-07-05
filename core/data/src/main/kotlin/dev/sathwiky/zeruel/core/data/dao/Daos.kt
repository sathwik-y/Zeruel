package dev.sathwiky.zeruel.core.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import dev.sathwiky.zeruel.core.data.entity.AuditChainEntity
import dev.sathwiky.zeruel.core.data.entity.ExecutionEntity
import dev.sathwiky.zeruel.core.data.entity.InteractionEntity
import dev.sathwiky.zeruel.core.data.entity.LearnerSuggestionEntity
import dev.sathwiky.zeruel.core.data.entity.McpClientEntity
import dev.sathwiky.zeruel.core.data.entity.MemoryEntryEntity
import dev.sathwiky.zeruel.core.data.entity.SkillEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AuditChainDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: AuditChainEntity)

    @Query("SELECT * FROM audit_chain ORDER BY createdAt ASC, rowid ASC")
    suspend fun all(): List<AuditChainEntity>

    @Query("SELECT * FROM audit_chain ORDER BY createdAt DESC, rowid DESC")
    fun stream(): Flow<List<AuditChainEntity>>

    @Query("SELECT * FROM audit_chain ORDER BY createdAt DESC, rowid DESC LIMIT 1")
    suspend fun latest(): AuditChainEntity?

    @Query("SELECT COUNT(*) FROM audit_chain")
    suspend fun count(): Int
}

@Dao
interface InteractionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: InteractionEntity)

    @Query("SELECT * FROM interactions ORDER BY timestamp DESC")
    fun stream(): Flow<List<InteractionEntity>>

    @Query("SELECT * FROM interactions WHERE id = :id")
    suspend fun byId(id: String): InteractionEntity?
}

@Dao
interface ExecutionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ExecutionEntity>)

    @Query("SELECT * FROM executions WHERE interactionId = :interactionId ORDER BY stepIndex ASC")
    suspend fun forInteraction(interactionId: String): List<ExecutionEntity>
}

@Dao
interface SkillDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SkillEntity)

    @Query("SELECT * FROM skills ORDER BY displayName ASC")
    fun stream(): Flow<List<SkillEntity>>

    @Query("SELECT * FROM skills ORDER BY displayName ASC")
    suspend fun allOnce(): List<SkillEntity>

    @Query("SELECT * FROM skills WHERE packageName = :pkg LIMIT 1")
    suspend fun byPackage(pkg: String): SkillEntity?
}

@Dao
interface MemoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MemoryEntryEntity)

    @Query("SELECT * FROM memory_entries WHERE source = :source ORDER BY sourceTimestamp DESC")
    suspend fun bySource(source: String): List<MemoryEntryEntity>

    /** Highest source timestamp already indexed for a source — the watermark for incremental indexing. */
    @Query("SELECT MAX(sourceTimestamp) FROM memory_entries WHERE source = :source")
    suspend fun maxSourceTimestamp(source: String): Long?

    @Query("DELETE FROM memory_entries WHERE source = :source")
    suspend fun deleteSource(source: String)

    @Query("SELECT * FROM memory_entries")
    suspend fun all(): List<MemoryEntryEntity>

    @Query(
        "SELECT * FROM memory_entries WHERE rowid IN " +
            "(SELECT rowid FROM memory_fts WHERE memory_fts MATCH :query)",
    )
    suspend fun searchKeyword(query: String): List<MemoryEntryEntity>

    @Query("DELETE FROM memory_entries WHERE retentionExpiresAt IS NOT NULL AND retentionExpiresAt <= :now")
    suspend fun deleteExpired(now: Long): Int

    @Query("DELETE FROM memory_entries")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM memory_entries")
    suspend fun count(): Int
}

@Dao
interface McpClientDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: McpClientEntity)

    @Query("SELECT * FROM mcp_clients ORDER BY createdAt DESC")
    fun stream(): Flow<List<McpClientEntity>>

    @Query("SELECT * FROM mcp_clients WHERE apiKeyHash = :hash LIMIT 1")
    suspend fun byKeyHash(hash: String): McpClientEntity?

    @Query("UPDATE mcp_clients SET lastUsedAt = :ts WHERE id = :id")
    suspend fun touch(id: String, ts: Long)

    @Query("DELETE FROM mcp_clients WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface LearnerSuggestionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LearnerSuggestionEntity)

    @Query("SELECT * FROM learner_suggestions WHERE status = 'pending' ORDER BY rowid DESC")
    fun pending(): Flow<List<LearnerSuggestionEntity>>

    @Query("UPDATE learner_suggestions SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: String, status: String)
}
