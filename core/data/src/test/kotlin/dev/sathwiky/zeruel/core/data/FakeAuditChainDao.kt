package dev.sathwiky.zeruel.core.data

import dev.sathwiky.zeruel.core.data.dao.AuditChainDao
import dev.sathwiky.zeruel.core.data.entity.AuditChainEntity
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * In-memory [AuditChainDao] for pure-JVM tests. Mirrors the real ordering semantics: rows are
 * returned in insertion order for equal `createdAt` (the production query orders by createdAt then
 * rowid). Includes [overwriteEntryData] to simulate on-disk tampering.
 */
class FakeAuditChainDao : AuditChainDao {
    private val rows = mutableListOf<AuditChainEntity>()
    private val state = MutableStateFlow<List<AuditChainEntity>>(emptyList())

    override suspend fun insert(entry: AuditChainEntity) {
        rows.add(entry)
        state.value = rows.toList().asReversed()
    }

    override suspend fun all(): List<AuditChainEntity> = rows.toList()

    override fun stream(): Flow<List<AuditChainEntity>> = state

    override suspend fun latest(): AuditChainEntity? = rows.lastOrNull()

    override suspend fun count(): Int = rows.size

    /** Simulates an attacker editing stored entry data without recomputing the hashes. */
    fun overwriteEntryData(index: Int, transform: (String) -> String) {
        rows[index] = rows[index].copy(entryData = transform(rows[index].entryData))
    }
}
