package dev.sathwik.atlas.core.data

import androidx.room.Database
import androidx.room.RoomDatabase
import dev.sathwik.atlas.core.data.dao.AuditChainDao
import dev.sathwik.atlas.core.data.dao.ExecutionDao
import dev.sathwik.atlas.core.data.dao.InteractionDao
import dev.sathwik.atlas.core.data.dao.LearnerSuggestionDao
import dev.sathwik.atlas.core.data.dao.McpClientDao
import dev.sathwik.atlas.core.data.dao.MemoryDao
import dev.sathwik.atlas.core.data.dao.SkillDao
import dev.sathwik.atlas.core.data.entity.AuditChainEntity
import dev.sathwik.atlas.core.data.entity.ExecutionEntity
import dev.sathwik.atlas.core.data.entity.InteractionEntity
import dev.sathwik.atlas.core.data.entity.LearnerSuggestionEntity
import dev.sathwik.atlas.core.data.entity.McpClientEntity
import dev.sathwik.atlas.core.data.entity.MemoryEntryEntity
import dev.sathwik.atlas.core.data.entity.MemoryFtsEntity
import dev.sathwik.atlas.core.data.entity.SkillEntity

@Database(
    entities = [
        InteractionEntity::class,
        ExecutionEntity::class,
        SkillEntity::class,
        MemoryEntryEntity::class,
        MemoryFtsEntity::class,
        AuditChainEntity::class,
        McpClientEntity::class,
        LearnerSuggestionEntity::class,
    ],
    version = 2,
    exportSchema = false,
)
abstract class AtlasDatabase : RoomDatabase() {
    abstract fun auditChainDao(): AuditChainDao
    abstract fun interactionDao(): InteractionDao
    abstract fun executionDao(): ExecutionDao
    abstract fun skillDao(): SkillDao
    abstract fun memoryDao(): MemoryDao
    abstract fun mcpClientDao(): McpClientDao
    abstract fun learnerSuggestionDao(): LearnerSuggestionDao

    companion object {
        const val NAME = "atlas.db"
    }
}
