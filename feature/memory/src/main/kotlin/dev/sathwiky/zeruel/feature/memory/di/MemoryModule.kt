package dev.sathwiky.zeruel.feature.memory.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.sathwiky.zeruel.core.common.ZeruelClock
import dev.sathwiky.zeruel.core.data.dao.MemoryDao
import dev.sathwiky.zeruel.feature.memory.Embedder
import dev.sathwiky.zeruel.feature.memory.MemorySourceReader
import dev.sathwiky.zeruel.feature.memory.index.MemoryIndexer
import dev.sathwiky.zeruel.feature.memory.onnx.MiniLmModelProvider
import dev.sathwiky.zeruel.feature.memory.onnx.OnnxMiniLmEmbedder
import dev.sathwiky.zeruel.feature.memory.retention.RetentionPolicy
import dev.sathwiky.zeruel.feature.memory.search.MemorySearchEngine
import dev.sathwiky.zeruel.feature.memory.sms.SmsReader
import dev.sathwiky.zeruel.feature.memory.store.MemoryStore
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object MemoryModule {

    @Provides @Singleton
    fun modelProvider(@ApplicationContext c: Context) = MiniLmModelProvider(c)

    @Provides @Singleton
    fun embedder(p: MiniLmModelProvider): Embedder = OnnxMiniLmEmbedder(p)

    @Provides @Singleton
    fun readers(@ApplicationContext c: Context): List<MemorySourceReader> = listOf(SmsReader(c))

    @Provides @Singleton
    fun store(dao: MemoryDao): MemoryStore = MemoryStore(dao)

    @Provides @Singleton
    fun retentionPolicy(): RetentionPolicy = RetentionPolicy.DEFAULT

    @Provides @Singleton
    fun searchEngine(embedder: Embedder): MemorySearchEngine = MemorySearchEngine(embedder)

    @Provides @Singleton
    fun indexer(
        readers: List<@JvmSuppressWildcards MemorySourceReader>,
        embedder: Embedder,
        store: MemoryStore,
        policy: RetentionPolicy,
        clock: ZeruelClock,
    ): MemoryIndexer = MemoryIndexer(readers, embedder, store, policy, clock)
}
