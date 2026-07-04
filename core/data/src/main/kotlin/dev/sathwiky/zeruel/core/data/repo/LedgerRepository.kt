package dev.sathwiky.zeruel.core.data.repo

import dev.sathwiky.zeruel.core.common.ZeruelClock
import dev.sathwiky.zeruel.core.common.GENESIS_HASH
import dev.sathwiky.zeruel.core.common.LedgerHashing
import dev.sathwiky.zeruel.core.data.dao.AuditChainDao
import dev.sathwiky.zeruel.core.data.mapper.toAuditEntity
import dev.sathwiky.zeruel.core.data.mapper.toLedgerEntry
import dev.sathwiky.zeruel.core.model.ExecutionStep
import dev.sathwiky.zeruel.core.model.LedgerEntry
import dev.sathwiky.zeruel.core.model.Outcome
import dev.sathwiky.zeruel.core.model.TriggerType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

/** Result of walking the trust-ledger hash chain. */
sealed interface ChainVerification {
    data object Valid : ChainVerification
    data class Broken(val atIndex: Int, val reason: String) : ChainVerification
}

/**
 * The trust ledger. Every [append] binds the new entry's hash to the previous entry's hash, so the
 * chain is tamper-evident: editing any past entry's data invalidates every subsequent [entryHash],
 * which [verifyChain] detects.
 */
@Singleton
class LedgerRepository @Inject constructor(
    private val dao: AuditChainDao,
    private val clock: ZeruelClock,
) {
    // The chain is a read-latest → hash → insert critical section. Voice (Default), chat (Main) and
    // concurrent MCP requests all append, so without serialization two appends can read the same
    // prevHash and fork the chain, making verifyChain() report false tampering. One writer at a time.
    private val appendLock = Mutex()

    suspend fun append(
        trigger: TriggerType,
        triggerSource: String,
        intent: String,
        steps: List<ExecutionStep>,
        outcome: Outcome,
        interactionId: String?,
    ): LedgerEntry = appendLock.withLock {
        val prevHash = dao.latest()?.entryHash ?: GENESIS_HASH
        val base = LedgerEntry(
            id = UUID.randomUUID().toString(),
            timestampIso = clock.nowIso(),
            trigger = trigger,
            triggerSource = triggerSource,
            intent = intent,
            steps = steps,
            outcome = outcome,
            prevHash = prevHash,
            entryHash = "",
        )
        val entryHash = LedgerHashing.entryHash(base.canonicalData(), prevHash)
        val finalEntry = base.copy(entryHash = entryHash)
        dao.insert(finalEntry.toAuditEntity(interactionId, clock.nowEpochMillis()))
        finalEntry
    }

    fun stream(): Flow<List<LedgerEntry>> =
        dao.stream().map { rows -> rows.map { it.toLedgerEntry() } }

    /** Walks the whole chain; returns [ChainVerification.Broken] at the first inconsistency. */
    suspend fun verifyChain(): ChainVerification {
        val rows = dao.all()
        var expectedPrev = GENESIS_HASH
        rows.forEachIndexed { index, row ->
            val entry = row.toLedgerEntry()
            if (entry.prevHash != expectedPrev) {
                return ChainVerification.Broken(index, "prevHash mismatch")
            }
            val recomputed = LedgerHashing.entryHash(entry.canonicalData(), entry.prevHash)
            if (recomputed != entry.entryHash || recomputed != row.entryHash) {
                return ChainVerification.Broken(index, "entryHash mismatch (tampered data)")
            }
            expectedPrev = entry.entryHash
        }
        return ChainVerification.Valid
    }
}
