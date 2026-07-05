package dev.sathwiky.zeruel.core.data.di

import android.content.Context
import androidx.room.Room
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.sathwiky.zeruel.core.common.ZeruelClock
import dev.sathwiky.zeruel.core.common.SystemZeruelClock
import dev.sathwiky.zeruel.core.data.ZERUEL_MIGRATIONS
import dev.sathwiky.zeruel.core.data.ZeruelDatabase
import dev.sathwiky.zeruel.core.data.dao.AuditChainDao
import dev.sathwiky.zeruel.core.data.dao.ExecutionDao
import dev.sathwiky.zeruel.core.data.dao.InteractionDao
import dev.sathwiky.zeruel.core.data.dao.LearnerSuggestionDao
import dev.sathwiky.zeruel.core.data.dao.McpClientDao
import dev.sathwiky.zeruel.core.data.dao.MemoryDao
import dev.sathwiky.zeruel.core.data.dao.SkillDao
import dev.sathwiky.zeruel.core.data.security.DatabaseKeyProvider
import dev.sathwiky.zeruel.core.data.security.KeystoreDatabaseKeyProvider
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides
    @Singleton
    fun provideClock(): ZeruelClock = SystemZeruelClock

    @Provides
    @Singleton
    fun provideKeyProvider(@ApplicationContext context: Context): DatabaseKeyProvider =
        KeystoreDatabaseKeyProvider(context)

    @Provides
    @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        keyProvider: DatabaseKeyProvider,
    ): ZeruelDatabase {
        System.loadLibrary("sqlcipher")
        val factory = SupportOpenHelperFactory(keyProvider.passphrase())
        return Room.databaseBuilder(context, ZeruelDatabase::class.java, ZeruelDatabase.NAME)
            .openHelperFactory(factory)
            .addMigrations(*ZERUEL_MIGRATIONS)
            // Backstop only: real migrations above preserve data across the schema versions we ship.
            .fallbackToDestructiveMigration()
            .build()
    }

    @Provides fun provideAuditChainDao(db: ZeruelDatabase): AuditChainDao = db.auditChainDao()
    @Provides fun provideInteractionDao(db: ZeruelDatabase): InteractionDao = db.interactionDao()
    @Provides fun provideExecutionDao(db: ZeruelDatabase): ExecutionDao = db.executionDao()
    @Provides fun provideSkillDao(db: ZeruelDatabase): SkillDao = db.skillDao()
    @Provides fun provideMemoryDao(db: ZeruelDatabase): MemoryDao = db.memoryDao()
    @Provides fun provideMcpClientDao(db: ZeruelDatabase): McpClientDao = db.mcpClientDao()
    @Provides fun provideLearnerSuggestionDao(db: ZeruelDatabase): LearnerSuggestionDao =
        db.learnerSuggestionDao()
}
