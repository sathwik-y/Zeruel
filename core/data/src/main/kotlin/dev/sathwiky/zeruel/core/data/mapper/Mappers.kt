package dev.sathwiky.zeruel.core.data.mapper

import dev.sathwiky.zeruel.core.common.ZeruelJson
import dev.sathwiky.zeruel.core.data.entity.AuditChainEntity
import dev.sathwiky.zeruel.core.data.entity.SkillEntity
import dev.sathwiky.zeruel.core.model.LedgerEntry
import dev.sathwiky.zeruel.core.model.SkillRecord
import dev.sathwiky.zeruel.core.model.SkillSource
import dev.sathwiky.zeruel.core.model.TrustLevel
import kotlinx.serialization.encodeToString

/** Serialise a domain ledger entry into its audit-chain row. */
fun LedgerEntry.toAuditEntity(linkedInteractionId: String?, createdAt: Long): AuditChainEntity =
    AuditChainEntity(
        id = id,
        linkedInteractionId = linkedInteractionId,
        prevHash = prevHash,
        entryHash = entryHash,
        entryData = ZeruelJson.encodeToString(this),
        createdAt = createdAt,
    )

/** Reconstruct the domain entry from its stored JSON. */
fun AuditChainEntity.toLedgerEntry(): LedgerEntry =
    ZeruelJson.decodeFromString(LedgerEntry.serializer(), entryData)

/** Skill row → domain record. Enum strings degrade to safe defaults if stored data is unexpected. */
fun SkillEntity.toSkillRecord(): SkillRecord = SkillRecord(
    id = id,
    packageName = packageName,
    displayName = displayName,
    version = version,
    source = runCatching { SkillSource.valueOf(source) }.getOrDefault(SkillSource.BUILTIN),
    trustLevel = runCatching { TrustLevel.valueOf(trustLevel) }.getOrDefault(TrustLevel.ASK_EVERY_TIME),
    enabled = enabled,
    healthScore = healthScore,
    manifestJson = manifestJson,
)

/** Domain record → skill row. */
fun SkillRecord.toSkillEntity(): SkillEntity = SkillEntity(
    id = id,
    packageName = packageName,
    displayName = displayName,
    version = version,
    source = source.name,
    trustLevel = trustLevel.name,
    enabled = enabled,
    healthScore = healthScore,
    manifestJson = manifestJson,
)
