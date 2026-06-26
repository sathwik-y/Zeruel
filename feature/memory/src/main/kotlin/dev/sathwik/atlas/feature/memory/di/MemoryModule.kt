package dev.sathwik.atlas.feature.memory.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.sathwik.atlas.core.common.AtlasClock
import dev.sathwik.atlas.core.data.dao.MemoryDao
import dev.sathwik.atlas.feature.memory.Embedder
import dev.sathwik.atlas.feature.memory.MemorySourceReader
import dev.sathwik.atlas.feature.memory.index.MemoryIndexer
import dev.sathwik.atlas.feature.memory.onnx.MiniLmModelProvider
import dev.sathwik.atlas.feature.memory.onnx.OnnxMiniLmEmbedder
import dev.sathwik.atlas.feature.memory.retention.RetentionPolicy
import dev.sathwik.atlas.feature.memory.search.MemorySearchEngine
import dev.sathwik.atlas.feature.memory.sms.SmsReader
import dev.sathwik.atlas.feature.memory.store.MemoryStore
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
        readers: List<MemorySourceReader>,
        embedder: Embedder,
        store: MemoryStore,
        policy: RetentionPolicy,
        clock: AtlasClock,
    ): MemoryIndexer = MemoryIndexer(readers, embedder, store, policy, clock)
}
