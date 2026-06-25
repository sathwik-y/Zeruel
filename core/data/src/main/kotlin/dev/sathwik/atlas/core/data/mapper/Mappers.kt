package dev.sathwik.atlas.core.data.mapper

import dev.sathwik.atlas.core.common.AtlasJson
import dev.sathwik.atlas.core.data.entity.AuditChainEntity
import dev.sathwik.atlas.core.model.LedgerEntry
import kotlinx.serialization.encodeToString

/** Serialise a domain ledger entry into its audit-chain row. */
fun LedgerEntry.toAuditEntity(linkedInteractionId: String?, createdAt: Long): AuditChainEntity =
    AuditChainEntity(
        id = id,
        linkedInteractionId = linkedInteractionId,
        prevHash = prevHash,
        entryHash = entryHash,
        entryData = AtlasJson.encodeToString(this),
        createdAt = createdAt,
    )

/** Reconstruct the domain entry from its stored JSON. */
fun AuditChainEntity.toLedgerEntry(): LedgerEntry =
    AtlasJson.decodeFromString(LedgerEntry.serializer(), entryData)
