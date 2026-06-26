package dev.sathwik.atlas.core.data.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.sathwik.atlas.core.common.AtlasClock
import dev.sathwik.atlas.core.common.SystemAtlasClock
import dev.sathwik.atlas.core.data.AtlasDatabase
import dev.sathwik.atlas.core.data.dao.AuditChainDao
import dev.sathwik.atlas.core.data.dao.ExecutionDao
import dev.sathwik.atlas.core.data.dao.InteractionDao
import dev.sathwik.atlas.core.data.dao.LearnerSuggestionDao
import dev.sathwik.atlas.core.data.dao.McpClientDao
import dev.sathwik.atlas.core.data.dao.MemoryDao
import dev.sathwik.atlas.core.data.dao.SkillDao
import dev.sathwik.atlas.core.data.security.DatabaseKeyProvider
import dev.sathwik.atlas.core.data.security.KeystoreDatabaseKeyProvider
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideClock(): AtlasClock = SystemAtlasClock

    @Provides
    @Singleton
    fun provideKeyProvider(@ApplicationContext context: Context): DatabaseKeyProvider =
        KeystoreDatabaseKeyProvider(context)

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        keyProvider: DatabaseKeyProvider,
    ): AtlasDatabase {
        System.loadLibrary("sqlcipher")
        val factory = SupportOpenHelperFactory(keyProvider.passphrase())
        return Room.databaseBuilder(context, AtlasDatabase::class.java, AtlasDatabase.NAME)
            .openHelperFactory(factory)
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides fun provideAuditChainDao(db: AtlasDatabase): AuditChainDao = db.auditChainDao()
    @Provides fun provideInteractionDao(db: AtlasDatabase): InteractionDao = db.interactionDao()
    @Provides fun provideExecutionDao(db: AtlasDatabase): ExecutionDao = db.executionDao()
    @Provides fun provideSkillDao(db: AtlasDatabase): SkillDao = db.skillDao()
    @Provides fun provideMemoryDao(db: AtlasDatabase): MemoryDao = db.memoryDao()
    @Provides fun provideMcpClientDao(db: AtlasDatabase): McpClientDao = db.mcpClientDao()
    @Provides fun provideLearnerSuggestionDao(db: AtlasDatabase): LearnerSuggestionDao =
        db.learnerSuggestionDao()
}
