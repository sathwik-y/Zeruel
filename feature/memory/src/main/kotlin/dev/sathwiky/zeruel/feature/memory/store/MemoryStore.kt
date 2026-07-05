package dev.sathwiky.zeruel.feature.memory.store

import dev.sathwiky.zeruel.core.data.dao.MemoryDao
import dev.sathwiky.zeruel.core.data.entity.MemoryEntryEntity
import dev.sathwiky.zeruel.core.model.MemorySource
import dev.sathwiky.zeruel.feature.memory.RawRecord

/** Persistence wrapper around MemoryDao: maps RawRecord ↔ entity and exposes retention/forget. */
class MemoryStore(private val dao: MemoryDao) {

    suspend fun upsert(record: RawRecord, embedding: ByteArray?, indexedAt: Long, expiresAt: Long?) {
        dao.upsert(
            MemoryEntryEntity(
                id = "${record.source.name}:${record.externalId}",
                source = record.source.name,
                externalId = record.externalId,
                subject = record.subject,
                content = record.content,
                metadataJson = encodeMetadata(record.metadata),
                embedding = embedding,
                indexedAt = indexedAt,
                retentionExpiresAt = expiresAt,
                sourceTimestamp = record.timestampMillis,
            ),
        )
    }

    /** Watermark for incremental indexing: the newest source timestamp already stored (MIN if none). */
    suspend fun maxTimestamp(source: MemorySource): Long =
        dao.maxSourceTimestamp(source.name) ?: Long.MIN_VALUE

    suspend fun all(): List<MemoryEntryEntity> = dao.all()
    suspend fun bySource(source: MemorySource): List<MemoryEntryEntity> = dao.bySource(source.name)
    suspend fun keywordSearch(query: String): List<MemoryEntryEntity> = dao.searchKeyword(query)
    suspend fun forget(source: MemorySource) = dao.deleteSource(source.name)
    suspend fun forgetAll() = dao.deleteAll()
    suspend fun purgeExpired(now: Long): Int = dao.deleteExpired(now)
    suspend fun count(): Int = dao.count()

    private fun encodeMetadata(meta: Map<String, String>): String =
        if (meta.isEmpty()) "{}" else meta.entries.joinToString(",", "{", "}") { (k, v) ->
            "${jsonStr(k)}:${jsonStr(v)}"
        }

    private fun jsonStr(s: String): String =
        "\"" + s.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
}
