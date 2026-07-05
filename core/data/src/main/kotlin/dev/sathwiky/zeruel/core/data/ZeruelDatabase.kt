package dev.sathwiky.zeruel.core.data

import androidx.room.Database
import androidx.room.RoomDatabase
import dev.sathwiky.zeruel.core.data.dao.AuditChainDao
import dev.sathwiky.zeruel.core.data.dao.ExecutionDao
import dev.sathwiky.zeruel.core.data.dao.InteractionDao
import dev.sathwiky.zeruel.core.data.dao.LearnerSuggestionDao
import dev.sathwiky.zeruel.core.data.dao.McpClientDao
import dev.sathwiky.zeruel.core.data.dao.MemoryDao
import dev.sathwiky.zeruel.core.data.dao.SkillDao
import dev.sathwiky.zeruel.core.data.entity.AuditChainEntity
import dev.sathwiky.zeruel.core.data.entity.ExecutionEntity
import dev.sathwiky.zeruel.core.data.entity.InteractionEntity
import dev.sathwiky.zeruel.core.data.entity.LearnerSuggestionEntity
import dev.sathwiky.zeruel.core.data.entity.McpClientEntity
import dev.sathwiky.zeruel.core.data.entity.MemoryEntryEntity
import dev.sathwiky.zeruel.core.data.entity.MemoryFtsEntity
import dev.sathwiky.zeruel.core.data.entity.SkillEntity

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
    version = 3,
    exportSchema = false,
)
abstract class ZeruelDatabase : RoomDatabase() {
    abstract fun auditChainDao(): AuditChainDao
    abstract fun interactionDao(): InteractionDao
    abstract fun executionDao(): ExecutionDao
    abstract fun skillDao(): SkillDao
    abstract fun memoryDao(): MemoryDao
    abstract fun mcpClientDao(): McpClientDao
    abstract fun learnerSuggestionDao(): LearnerSuggestionDao

    companion object {
        const val NAME = "zeruel.db"
    }
}
