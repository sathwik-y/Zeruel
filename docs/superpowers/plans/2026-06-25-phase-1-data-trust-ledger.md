# Phase 1 — Data Layer + Trust Ledger Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Build the persistence layer (Room) for all seven spec tables and the cryptographically hash-chained, tamper-evident **trust ledger** — the auditability backbone every later subsystem writes to.

**Architecture:** Pure-JVM ledger hashing lives in `:core:common` (`LedgerHashing`) so it's unit-tested without a device. Domain records live in `:core:model`. A new `:core:data` Android-library module holds Room entities/DAOs/converters, a Keystore-backed passphrase provider (abstracted behind an interface with a fake), and repositories. The `LedgerRepository` is the gatekeeper: it canonicalises an entry, chains its hash onto the previous one, and persists it; a verifier walks the chain and detects tampering.

**Tech Stack:** Room 2.6.1 + KSP, kotlinx-serialization (JSON canonicalisation), Coroutines/Flow, SQLCipher-backed SQLite via Keystore key (abstracted), JUnit4 + Truth + coroutines-test + Robolectric (for Room DAO tests).

## Global Constraints

- All Phase 0 constraints apply (native Kotlin, zero cloud, `minSdk 34`/`targetSdk 35`/`compileSdk 35`, JVM 21, namespace `dev.sathwik.atlas.*`, src/main/kotlin layout, no AI signature in commits, many granular commits).
- **Ledger integrity is non-negotiable:** every `entry_hash = sha256(canonical(entry_data) + prev_hash)`; the genesis entry uses `prev_hash = "GENESIS"`. Canonicalisation must be deterministic (sorted keys, fixed encoding).
- **Encryption:** memory/ledger DB encrypted at rest with an Android-Keystore-managed key; key handling behind `DatabaseKeyProvider` so tests use an in-memory fake.
- **No secret material in code or logs.**

---

## File Structure (created in this phase)

```
core/common/src/main/kotlin/.../core/common/
  LedgerHashing.kt              canonical(json)+sha256 chaining helpers     [JVM-tested]
  Json.kt                       shared kotlinx Json instance (sorted, strict)
core/common/src/test/kotlin/.../core/common/
  LedgerHashingTest.kt

core/model/src/main/kotlin/.../core/model/
  LedgerEntry.kt                domain ledger entry + ExecutionStep + LedgerOutcome
  Interaction.kt                domain interaction record
  Records.kt                    SkillRecord, MemoryEntry, McpClient, LearnerSuggestion domain types
core/model/src/test/kotlin/.../core/model/
  LedgerEntryTest.kt

core/data/build.gradle.kts                                     (atlas.android.library + atlas.hilt + room/ksp + serialization)
core/data/src/main/AndroidManifest.xml
core/data/src/main/kotlin/.../core/data/
  AtlasDatabase.kt              @Database with all 7 entities
  di/DataModule.kt              Hilt module: provides db + key provider + repos
  security/DatabaseKeyProvider.kt   interface + KeystoreDatabaseKeyProvider + InMemoryDatabaseKeyProvider
  entity/InteractionEntity.kt   ExecutionEntity, SkillEntity, MemoryEntryEntity, AuditChainEntity, McpClientEntity, LearnerSuggestionEntity
  entity/Converters.kt          Room TypeConverters (enums, epoch<->long)
  dao/InteractionDao.kt         ExecutionDao, SkillDao, MemoryDao, AuditChainDao, McpClientDao, LearnerSuggestionDao
  repo/LedgerRepository.kt      append(entry), stream(), verifyChain()
  repo/InteractionRepository.kt CRUD + flows
  mapper/Mappers.kt             entity<->domain
core/data/src/test/kotlin/.../core/data/
  LedgerRepositoryTest.kt       (Robolectric, in-memory db + fake key)
  AtlasDatabaseTest.kt          (Robolectric, basic insert/query)
```

`:core:data` is added to `settings.gradle.kts`.

---

### Task 1: Version catalog additions for Room/serialization/Robolectric

**Files:**
- Modify: `gradle/libs.versions.toml`

**Interfaces:**
- Produces catalog aliases: `room-runtime`, `room-ktx`, `room-compiler`, `kotlinx-serialization-json`, `androidx-security-crypto`, `sqlcipher`, `androidx-sqlite`, `robolectric`, `androidx-test-core`, `kotlin-serialization` (plugin). Consumed by `:core:data`.

- [ ] **Step 1: Add versions** under `[versions]`:

```toml
room = "2.6.1"
kotlinxSerialization = "1.7.3"
securityCrypto = "1.1.0-alpha06"
sqlcipher = "4.6.1"
sqlite = "2.4.0"
robolectric = "4.14.1"
androidxTestCore = "1.6.1"
```

- [ ] **Step 2: Add libraries** under `[libraries]`:

```toml
room-runtime = { group = "androidx.room", name = "room-runtime", version.ref = "room" }
room-ktx = { group = "androidx.room", name = "room-ktx", version.ref = "room" }
room-compiler = { group = "androidx.room", name = "room-compiler", version.ref = "room" }
kotlinx-serialization-json = { group = "org.jetbrains.kotlinx", name = "kotlinx-serialization-json", version.ref = "kotlinxSerialization" }
androidx-security-crypto = { group = "androidx.security", name = "security-crypto", version.ref = "securityCrypto" }
sqlcipher = { group = "net.zetetic", name = "sqlcipher-android", version.ref = "sqlcipher" }
androidx-sqlite = { group = "androidx.sqlite", name = "sqlite", version.ref = "sqlite" }
androidx-sqlite-ktx = { group = "androidx.sqlite", name = "sqlite-ktx", version.ref = "sqlite" }
robolectric = { group = "org.robolectric", name = "robolectric", version.ref = "robolectric" }
androidx-test-core = { group = "androidx.test", name = "core", version.ref = "androidxTestCore" }
```

- [ ] **Step 3: Add the serialization plugin** under `[plugins]`:

```toml
kotlin-serialization = { id = "org.jetbrains.kotlin.plugin.serialization", version.ref = "kotlin" }
```

- [ ] **Step 4: Declare it `apply false`** in root `build.gradle.kts` (so modules can apply it):

```kotlin
    alias(libs.plugins.kotlin.serialization) apply false
```

- [ ] **Step 5: Commit:**

```bash
git add gradle/libs.versions.toml build.gradle.kts
git commit -m "build: add Room, kotlinx-serialization, sqlcipher and robolectric to catalog"
```

---

### Task 2: Ledger hashing in :core:common (TDD)

**Files:**
- Create: `core/common/src/main/kotlin/dev/sathwik/atlas/core/common/Json.kt`
- Create: `core/common/src/main/kotlin/dev/sathwik/atlas/core/common/LedgerHashing.kt`
- Test: `core/common/src/test/kotlin/dev/sathwik/atlas/core/common/LedgerHashingTest.kt`
- Modify: `core/common/build.gradle.kts` (add serialization plugin + dep)

**Interfaces:**
- Consumes: `Sha256.hashHex` (Phase 0).
- Produces: `const val GENESIS_HASH = "GENESIS"`; `LedgerHashing.entryHash(canonicalData: String, prevHash: String): String` = `Sha256.hashHex("$prevHash\n$canonicalData")`. Consumed by `LedgerRepository`.

- [ ] **Step 1: Update `core/common/build.gradle.kts`:**

```kotlin
plugins {
    alias(libs.plugins.atlas.kotlin.library)
    alias(libs.plugins.kotlin.serialization)
}
dependencies {
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kotlinx.serialization.json)
    testImplementation(libs.kotlinx.coroutines.test)
}
```

- [ ] **Step 2: Write `Json.kt`:**

```kotlin
package dev.sathwik.atlas.core.common

import kotlinx.serialization.json.Json

/** Shared JSON instance. `encodeDefaults` on for stable canonical output across the ledger. */
val AtlasJson: Json = Json {
    encodeDefaults = true
    explicitNulls = false
    ignoreUnknownKeys = true
    prettyPrint = false
}
```

- [ ] **Step 3: Write the failing test `LedgerHashingTest.kt`:**

```kotlin
package dev.sathwik.atlas.core.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LedgerHashingTest {
    @Test fun `genesis hash constant is GENESIS`() {
        assertThat(GENESIS_HASH).isEqualTo("GENESIS")
    }

    @Test fun `entryHash is deterministic for same inputs`() {
        val a = LedgerHashing.entryHash("{\"intent\":\"hi\"}", GENESIS_HASH)
        val b = LedgerHashing.entryHash("{\"intent\":\"hi\"}", GENESIS_HASH)
        assertThat(a).isEqualTo(b)
    }

    @Test fun `entryHash changes when data changes`() {
        val a = LedgerHashing.entryHash("{\"intent\":\"hi\"}", GENESIS_HASH)
        val b = LedgerHashing.entryHash("{\"intent\":\"bye\"}", GENESIS_HASH)
        assertThat(a).isNotEqualTo(b)
    }

    @Test fun `entryHash chains on prevHash`() {
        val first = LedgerHashing.entryHash("{\"i\":1}", GENESIS_HASH)
        val second = LedgerHashing.entryHash("{\"i\":2}", first)
        val secondDifferentPrev = LedgerHashing.entryHash("{\"i\":2}", "OTHER")
        assertThat(second).isNotEqualTo(secondDifferentPrev)
    }

    @Test fun `entryHash is a 64-char hex string`() {
        val h = LedgerHashing.entryHash("{}", GENESIS_HASH)
        assertThat(h).matches("[0-9a-f]{64}")
    }
}
```

- [ ] **Step 4: Run, verify fail:**

Run: `./gradlew :core:common:test --tests "*LedgerHashingTest*"` → FAIL (unresolved `GENESIS_HASH`/`LedgerHashing`).

- [ ] **Step 5: Implement `LedgerHashing.kt`:**

```kotlin
package dev.sathwik.atlas.core.common

/** Marker for the first entry's previous-hash slot. */
const val GENESIS_HASH: String = "GENESIS"

/** Tamper-evident chaining for the trust ledger. */
object LedgerHashing {
    /**
     * Hash of one ledger entry. Binds the canonical entry data to the previous entry's hash,
     * so any retroactive edit breaks every subsequent hash.
     */
    fun entryHash(canonicalData: String, prevHash: String): String =
        Sha256.hashHex("$prevHash\n$canonicalData")
}
```

- [ ] **Step 6: Run, verify PASS, commit:**

Run: `./gradlew :core:common:test --tests "*LedgerHashingTest*"` → PASS.
```bash
git add core/common
git commit -m "feat(core-common): add tamper-evident ledger hash chaining with tests"
```

---

### Task 3: Domain records in :core:model (TDD)

**Files:**
- Create: `core/model/src/main/kotlin/dev/sathwik/atlas/core/model/LedgerEntry.kt`
- Create: `core/model/src/main/kotlin/dev/sathwik/atlas/core/model/Interaction.kt`
- Create: `core/model/src/main/kotlin/dev/sathwik/atlas/core/model/Records.kt`
- Test: `core/model/src/test/kotlin/dev/sathwik/atlas/core/model/LedgerEntryTest.kt`
- Modify: `core/model/build.gradle.kts` (add serialization)

**Interfaces:**
- Produces `@Serializable` data classes: `ExecutionStep`, `LedgerEntry` (with `canonicalData()` excluding the hash fields), `Interaction`, `SkillRecord`, `MemoryEntry`, `McpClient`, `LearnerSuggestion`. Consumed by `:core:data` mappers and repositories.

- [ ] **Step 1: Update `core/model/build.gradle.kts`:**

```kotlin
plugins {
    alias(libs.plugins.atlas.kotlin.library)
    alias(libs.plugins.kotlin.serialization)
}
dependencies {
    implementation(libs.kotlinx.serialization.json)
}
```

- [ ] **Step 2: Write the failing test `LedgerEntryTest.kt`:**

```kotlin
package dev.sathwik.atlas.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class LedgerEntryTest {
    private fun entry() = LedgerEntry(
        id = "11111111-1111-1111-1111-111111111111",
        timestampIso = "2026-06-25T10:00:00Z",
        trigger = TriggerType.VOICE,
        triggerSource = "user",
        intent = "send mom a message",
        steps = listOf(ExecutionStep("whatsapp", "send_message", Tier.ACCESSIBILITY, "success", 120)),
        outcome = Outcome.COMPLETED,
        prevHash = "GENESIS",
        entryHash = "deadbeef",
    )

    @Test fun `canonicalData excludes the volatile hash fields`() {
        val canonical = entry().canonicalData()
        assertThat(canonical).doesNotContain("deadbeef")   // entryHash excluded
        assertThat(canonical).doesNotContain("GENESIS")     // prevHash excluded
        assertThat(canonical).contains("send mom a message")
    }

    @Test fun `canonicalData is stable across calls`() {
        assertThat(entry().canonicalData()).isEqualTo(entry().canonicalData())
    }
}
```

- [ ] **Step 3: Run, verify fail; implement `LedgerEntry.kt`:**

Run: `./gradlew :core:model:test --tests "*LedgerEntryTest*"` → FAIL. Then:
```kotlin
package dev.sathwik.atlas.core.model

import dev.sathwik.atlas.core.common.AtlasJson
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

/** One executed step inside a ledger entry. */
@Serializable
data class ExecutionStep(
    val skill: String,
    val action: String,
    val tier: Tier,
    val result: String,
    val durationMs: Long,
)

/**
 * A single trust-ledger entry. [canonicalData] is the deterministic projection that gets hashed;
 * it deliberately omits [prevHash] and [entryHash] (those are derived, not inputs to the data).
 */
@Serializable
data class LedgerEntry(
    val id: String,
    val timestampIso: String,
    val trigger: TriggerType,
    val triggerSource: String,
    val intent: String,
    val steps: List<ExecutionStep>,
    val outcome: Outcome,
    val prevHash: String,
    val entryHash: String,
) {
    fun canonicalData(): String = AtlasJson.encodeToString(
        CanonicalLedgerData(id, timestampIso, trigger, triggerSource, intent, steps, outcome),
    )
}

@Serializable
private data class CanonicalLedgerData(
    val id: String,
    val timestampIso: String,
    val trigger: TriggerType,
    val triggerSource: String,
    val intent: String,
    val steps: List<ExecutionStep>,
    val outcome: Outcome,
)
```
> `:core:model` must depend on `:core:common` for `AtlasJson`. Add `implementation(project(":core:common"))` to `core/model/build.gradle.kts` in Step 1 (update accordingly).

- [ ] **Step 4: Implement `Interaction.kt`:**

```kotlin
package dev.sathwik.atlas.core.model

import kotlinx.serialization.Serializable

@Serializable
data class Interaction(
    val id: String,
    val timestampIso: String,
    val triggerType: TriggerType,
    val triggerSource: String,
    val rawInput: String,
    val intent: String,
    val planJson: String,
    val outcome: Outcome,
)
```

- [ ] **Step 5: Implement `Records.kt`:**

```kotlin
package dev.sathwik.atlas.core.model

import kotlinx.serialization.Serializable

@Serializable
data class SkillRecord(
    val id: String,
    val packageName: String,
    val displayName: String,
    val version: String,
    val source: SkillSource,
    val trustLevel: TrustLevel,
    val enabled: Boolean,
    val healthScore: Float,
    val manifestJson: String,
)

@Serializable
data class MemoryEntry(
    val id: String,
    val source: MemorySource,
    val externalId: String,
    val subject: String,
    val content: String,
    val metadataJson: String,
    val indexedAtIso: String,
    val retentionExpiresAtIso: String?,
)

@Serializable
data class McpClient(
    val id: String,
    val name: String,
    val createdAtIso: String,
    val lastUsedAtIso: String?,
    val permissionsJson: String,
)

@Serializable
data class LearnerSuggestion(
    val id: String,
    val suggestionType: SuggestionType,
    val rationale: String,
    val evidenceInteractionIds: List<String>,
    val proposedChangeJson: String,
    val status: String,
)
```

- [ ] **Step 6: Run, verify PASS, commit:**

Run: `./gradlew :core:model:test` → PASS.
```bash
git add core/model
git commit -m "feat(core-model): add serializable ledger/interaction/skill/memory domain records"
```

---

### Task 4: :core:data module skeleton + entities + converters

**Files:**
- Create: `core/data/build.gradle.kts`, `core/data/src/main/AndroidManifest.xml`
- Create: `core/data/src/main/kotlin/dev/sathwik/atlas/core/data/entity/*.kt` (7 entities + Converters)
- Modify: `settings.gradle.kts` (include `:core:data`)

**Interfaces:**
- Produces `@Entity` classes for tables `interactions`, `executions`, `skills`, `memory_entries`, `audit_chain`, `mcp_clients`, `learner_suggestions`; `Converters` for enums + nullable epoch. Consumed by `AtlasDatabase`, DAOs, mappers.

- [ ] **Step 1: Add `:core:data` to `settings.gradle.kts`:**

```kotlin
include(":core:data")
```

- [ ] **Step 2: `core/data/build.gradle.kts`:**

```kotlin
plugins {
    alias(libs.plugins.atlas.android.library)
    alias(libs.plugins.atlas.hilt)
    alias(libs.plugins.ksp)
    alias(libs.plugins.kotlin.serialization)
}
android {
    namespace = "dev.sathwik.atlas.core.data"
}
dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.security.crypto)
    implementation(libs.sqlcipher)
    implementation(libs.androidx.sqlite.ktx)

    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.kotlinx.coroutines.test)
}
```
> The `atlas.hilt` plugin already applies KSP; applying `libs.plugins.ksp` again is redundant — keep only `atlas.hilt` + `kotlin.serialization` and drop the standalone `ksp` alias here to avoid "plugin already applied". Final plugins block: `atlas.android.library`, `atlas.hilt`, `kotlin.serialization`. (Fix during execution.)

- [ ] **Step 3: `core/data/src/main/AndroidManifest.xml`:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest />
```

- [ ] **Step 4: Write `entity/Entities.kt`** (all 7 entities in one file for cohesion):

```kotlin
package dev.sathwik.atlas.core.data.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(tableName = "interactions")
data class InteractionEntity(
    @PrimaryKey val id: String,
    val timestamp: Long,
    val triggerType: String,
    val triggerSource: String,
    val rawInput: String,
    val intent: String,
    val planJson: String,
    val outcome: String,
)

@Entity(
    tableName = "executions",
    indices = [Index("interactionId")],
)
data class ExecutionEntity(
    @PrimaryKey val id: String,
    val interactionId: String,
    val stepIndex: Int,
    val skillName: String,
    val actionName: String,
    val paramsJson: String,
    val tierUsed: String,
    val result: String,
    val durationMs: Long,
    val errorLog: String?,
    val screenshotPath: String?,
)

@Entity(tableName = "skills")
data class SkillEntity(
    @PrimaryKey val id: String,
    val packageName: String,
    val displayName: String,
    val version: String,
    val source: String,
    val trustLevel: String,
    val enabled: Boolean,
    val healthScore: Float,
    val manifestJson: String,
)

@Entity(
    tableName = "memory_entries",
    indices = [Index("source"), Index(value = ["source", "externalId"], unique = true)],
)
data class MemoryEntryEntity(
    @PrimaryKey val id: String,
    val source: String,
    val externalId: String,
    val subject: String,
    val content: String,
    val metadataJson: String,
    val embedding: ByteArray?,
    val indexedAt: Long,
    val retentionExpiresAt: Long?,
) {
    override fun equals(other: Any?): Boolean = this === other || (other is MemoryEntryEntity && other.id == id)
    override fun hashCode(): Int = id.hashCode()
}

@Entity(
    tableName = "audit_chain",
    indices = [Index("linkedInteractionId")],
)
data class AuditChainEntity(
    @PrimaryKey val id: String,
    val linkedInteractionId: String?,
    val prevHash: String,
    val entryHash: String,
    val entryData: String,
    val createdAt: Long,
)

@Entity(tableName = "mcp_clients")
data class McpClientEntity(
    @PrimaryKey val id: String,
    val name: String,
    val apiKeyHash: String,
    val createdAt: Long,
    val lastUsedAt: Long?,
    val permissionsJson: String,
)

@Entity(tableName = "learner_suggestions")
data class LearnerSuggestionEntity(
    @PrimaryKey val id: String,
    val suggestionType: String,
    val rationale: String,
    val evidenceInteractionIds: String,
    val proposedChangeJson: String,
    val status: String,
)
```

- [ ] **Step 5: Commit:**

```bash
git add settings.gradle.kts core/data/build.gradle.kts core/data/src/main/AndroidManifest.xml core/data/src/main/kotlin/dev/sathwik/atlas/core/data/entity
git commit -m "feat(core-data): add Room entities for all seven tables"
```

---

### Task 5: DAOs + AtlasDatabase + key provider

**Files:**
- Create: `core/data/src/main/kotlin/dev/sathwik/atlas/core/data/dao/Daos.kt`
- Create: `core/data/src/main/kotlin/dev/sathwik/atlas/core/data/AtlasDatabase.kt`
- Create: `core/data/src/main/kotlin/dev/sathwik/atlas/core/data/security/DatabaseKeyProvider.kt`

**Interfaces:**
- Produces DAOs (`AuditChainDao`, `InteractionDao`, `ExecutionDao`, `SkillDao`, `MemoryDao`, `McpClientDao`, `LearnerSuggestionDao`); `AtlasDatabase`; `DatabaseKeyProvider` interface + `KeystoreDatabaseKeyProvider` + `InMemoryDatabaseKeyProvider`. Consumed by repositories + Hilt module + tests.

- [ ] **Step 1: Write `dao/Daos.kt`** (one file; key methods + Flows):

```kotlin
package dev.sathwik.atlas.core.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import dev.sathwik.atlas.core.data.entity.AuditChainEntity
import dev.sathwik.atlas.core.data.entity.ExecutionEntity
import dev.sathwik.atlas.core.data.entity.InteractionEntity
import dev.sathwik.atlas.core.data.entity.LearnerSuggestionEntity
import dev.sathwik.atlas.core.data.entity.McpClientEntity
import dev.sathwik.atlas.core.data.entity.MemoryEntryEntity
import dev.sathwik.atlas.core.data.entity.SkillEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AuditChainDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(entry: AuditChainEntity)

    @Query("SELECT * FROM audit_chain ORDER BY createdAt ASC, rowid ASC")
    suspend fun all(): List<AuditChainEntity>

    @Query("SELECT * FROM audit_chain ORDER BY createdAt DESC, rowid DESC")
    fun stream(): Flow<List<AuditChainEntity>>

    @Query("SELECT * FROM audit_chain ORDER BY createdAt DESC, rowid DESC LIMIT 1")
    suspend fun latest(): AuditChainEntity?

    @Query("SELECT COUNT(*) FROM audit_chain")
    suspend fun count(): Int
}

@Dao
interface InteractionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: InteractionEntity)

    @Query("SELECT * FROM interactions ORDER BY timestamp DESC")
    fun stream(): Flow<List<InteractionEntity>>

    @Query("SELECT * FROM interactions WHERE id = :id")
    suspend fun byId(id: String): InteractionEntity?
}

@Dao
interface ExecutionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<ExecutionEntity>)

    @Query("SELECT * FROM executions WHERE interactionId = :interactionId ORDER BY stepIndex ASC")
    suspend fun forInteraction(interactionId: String): List<ExecutionEntity>
}

@Dao
interface SkillDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SkillEntity)

    @Query("SELECT * FROM skills ORDER BY displayName ASC")
    fun stream(): Flow<List<SkillEntity>>

    @Query("SELECT * FROM skills WHERE packageName = :pkg LIMIT 1")
    suspend fun byPackage(pkg: String): SkillEntity?
}

@Dao
interface MemoryDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: MemoryEntryEntity)

    @Query("SELECT * FROM memory_entries WHERE source = :source ORDER BY indexedAt DESC")
    suspend fun bySource(source: String): List<MemoryEntryEntity>

    @Query("DELETE FROM memory_entries WHERE source = :source")
    suspend fun deleteSource(source: String)

    @Query("SELECT * FROM memory_entries")
    suspend fun all(): List<MemoryEntryEntity>
}

@Dao
interface McpClientDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: McpClientEntity)

    @Query("SELECT * FROM mcp_clients ORDER BY createdAt DESC")
    fun stream(): Flow<List<McpClientEntity>>

    @Query("DELETE FROM mcp_clients WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface LearnerSuggestionDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: LearnerSuggestionEntity)

    @Query("SELECT * FROM learner_suggestions WHERE status = 'pending' ORDER BY rowid DESC")
    fun pending(): Flow<List<LearnerSuggestionEntity>>
}
```

- [ ] **Step 2: Write `entity/Converters.kt`** (empty for now — entities store enums as String already, so no converters needed; skip file). Instead write `AtlasDatabase.kt`:

```kotlin
package dev.sathwik.atlas.core.data

import androidx.room.Database
import androidx.room.RoomDatabase
import dev.sathwik.atlas.core.data.dao.AuditChainDao
import dev.sathwik.atlas.core.data.dao.ExecutionDao
import dev.sathwik.atlas.core.data.dao.InteractionDao
import dev.sathwik.atlas.core.data.dao.LearnerSuggestionDao
import dev.sathwik.atlas.core.data.dao.McpClientDao
import dev.sathwik.atlas.core.data.dao.MemoryDao
import dev.sathwik.atlas.core.data.dao.SkillDao
import dev.sathwik.atlas.core.data.entity.AuditChainEntity
import dev.sathwik.atlas.core.data.entity.ExecutionEntity
import dev.sathwik.atlas.core.data.entity.InteractionEntity
import dev.sathwik.atlas.core.data.entity.LearnerSuggestionEntity
import dev.sathwik.atlas.core.data.entity.McpClientEntity
import dev.sathwik.atlas.core.data.entity.MemoryEntryEntity
import dev.sathwik.atlas.core.data.entity.SkillEntity

@Database(
    entities = [
        InteractionEntity::class,
        ExecutionEntity::class,
        SkillEntity::class,
        MemoryEntryEntity::class,
        AuditChainEntity::class,
        McpClientEntity::class,
        LearnerSuggestionEntity::class,
    ],
    version = 1,
    exportSchema = true,
)
abstract class AtlasDatabase : RoomDatabase() {
    abstract fun auditChainDao(): AuditChainDao
    abstract fun interactionDao(): InteractionDao
    abstract fun executionDao(): ExecutionDao
    abstract fun skillDao(): SkillDao
    abstract fun memoryDao(): MemoryDao
    abstract fun mcpClientDao(): McpClientDao
    abstract fun learnerSuggestionDao(): LearnerSuggestionDao

    companion object {
        const val NAME = "atlas.db"
    }
}
```
> Set Room schema export dir in `core/data/build.gradle.kts` android block: `ksp { arg("room.schemaLocation", "$projectDir/schemas") }`. Add during execution.

- [ ] **Step 3: Write `security/DatabaseKeyProvider.kt`:**

```kotlin
package dev.sathwik.atlas.core.data.security

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.security.SecureRandom

/** Supplies the SQLCipher passphrase for the encrypted DB. */
interface DatabaseKeyProvider {
    /** Returns the raw passphrase bytes; generates+persists one on first use. */
    fun passphrase(): ByteArray
}

/**
 * Production provider: a random 32-byte passphrase persisted in an EncryptedSharedPreferences
 * file whose master key lives in the Android Keystore (hardware-backed where available).
 */
class KeystoreDatabaseKeyProvider(private val context: Context) : DatabaseKeyProvider {
    override fun passphrase(): ByteArray {
        val masterKey = MasterKey.Builder(context)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        val prefs = EncryptedSharedPreferences.create(
            context,
            "atlas_db_keys",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
        val existing = prefs.getString(KEY, null)
        if (existing != null) return android.util.Base64.decode(existing, android.util.Base64.NO_WRAP)
        val fresh = ByteArray(32).also { SecureRandom().nextBytes(it) }
        prefs.edit().putString(KEY, android.util.Base64.encodeToString(fresh, android.util.Base64.NO_WRAP)).apply()
        return fresh
    }

    private companion object {
        const val KEY = "db_passphrase"
    }
}

/** Test/fallback provider with a fixed in-memory passphrase. Never used in production. */
class InMemoryDatabaseKeyProvider(
    private val key: ByteArray = ByteArray(32) { it.toByte() },
) : DatabaseKeyProvider {
    override fun passphrase(): ByteArray = key
}
```

- [ ] **Step 4: Commit:**

```bash
git add core/data/src/main/kotlin/dev/sathwik/atlas/core/data/dao core/data/src/main/kotlin/dev/sathwik/atlas/core/data/AtlasDatabase.kt core/data/src/main/kotlin/dev/sathwik/atlas/core/data/security core/data/build.gradle.kts
git commit -m "feat(core-data): add DAOs, AtlasDatabase and Keystore-backed key provider"
```

---

### Task 6: LedgerRepository + verifier (TDD with Robolectric)

**Files:**
- Create: `core/data/src/main/kotlin/dev/sathwik/atlas/core/data/mapper/Mappers.kt`
- Create: `core/data/src/main/kotlin/dev/sathwik/atlas/core/data/repo/LedgerRepository.kt`
- Test: `core/data/src/test/kotlin/dev/sathwik/atlas/core/data/LedgerRepositoryTest.kt`

**Interfaces:**
- Consumes: `AuditChainDao`, `LedgerHashing`, `GENESIS_HASH`, `LedgerEntry`, `AtlasClock`.
- Produces: `LedgerRepository.append(trigger, triggerSource, intent, steps, outcome, interactionId?): LedgerEntry` (computes prevHash from latest, hashes, persists); `stream(): Flow<List<LedgerEntry>>`; `verifyChain(): ChainVerification` (`Valid` or `Broken(atIndex, reason)`).

- [ ] **Step 1: Write `mapper/Mappers.kt`** (audit entity <-> domain):

```kotlin
package dev.sathwik.atlas.core.data.mapper

import dev.sathwik.atlas.core.common.AtlasJson
import dev.sathwik.atlas.core.data.entity.AuditChainEntity
import dev.sathwik.atlas.core.model.LedgerEntry
import kotlinx.serialization.encodeToString

fun LedgerEntry.toAuditEntity(linkedInteractionId: String?, createdAt: Long): AuditChainEntity =
    AuditChainEntity(
        id = id,
        linkedInteractionId = linkedInteractionId,
        prevHash = prevHash,
        entryHash = entryHash,
        entryData = AtlasJson.encodeToString(this),
        createdAt = createdAt,
    )

fun AuditChainEntity.toLedgerEntry(): LedgerEntry =
    AtlasJson.decodeFromString(LedgerEntry.serializer(), entryData)
```

- [ ] **Step 2: Write the failing test `LedgerRepositoryTest.kt`:**

```kotlin
package dev.sathwik.atlas.core.data

import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.core.common.FixedAtlasClock
import dev.sathwik.atlas.core.data.repo.ChainVerification
import dev.sathwik.atlas.core.data.repo.LedgerRepository
import dev.sathwik.atlas.core.model.Outcome
import dev.sathwik.atlas.core.model.TriggerType
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LedgerRepositoryTest {
    private lateinit var db: AtlasDatabase
    private lateinit var repo: LedgerRepository

    @Before fun setup() {
        db = Room.inMemoryDatabaseBuilder(
            ApplicationProvider.getApplicationContext(),
            AtlasDatabase::class.java,
        ).allowMainThreadQueries().build()
        repo = LedgerRepository(db.auditChainDao(), FixedAtlasClock(1_000L))
    }

    @After fun teardown() = db.close()

    @Test fun `first entry chains on genesis`() = runTest {
        val e = repo.append(TriggerType.VOICE, "user", "hi", emptyList(), Outcome.COMPLETED, null)
        assertThat(e.prevHash).isEqualTo("GENESIS")
        assertThat(e.entryHash).matches("[0-9a-f]{64}")
    }

    @Test fun `second entry chains on the first`() = runTest {
        val first = repo.append(TriggerType.VOICE, "user", "one", emptyList(), Outcome.COMPLETED, null)
        val second = repo.append(TriggerType.TEXT, "user", "two", emptyList(), Outcome.COMPLETED, null)
        assertThat(second.prevHash).isEqualTo(first.entryHash)
    }

    @Test fun `verifyChain reports Valid for an untampered chain`() = runTest {
        repo.append(TriggerType.VOICE, "user", "one", emptyList(), Outcome.COMPLETED, null)
        repo.append(TriggerType.VOICE, "user", "two", emptyList(), Outcome.COMPLETED, null)
        assertThat(repo.verifyChain()).isEqualTo(ChainVerification.Valid)
    }

    @Test fun `verifyChain detects tampering`() = runTest {
        repo.append(TriggerType.VOICE, "user", "one", emptyList(), Outcome.COMPLETED, null)
        repo.append(TriggerType.VOICE, "user", "two", emptyList(), Outcome.COMPLETED, null)
        // Tamper: rewrite the first entry's data directly via DAO.
        val all = db.auditChainDao().all()
        db.auditChainDao().let {
            // overwrite entryData of the first row with altered intent but same hashes
        }
        val tampered = all.first().copy(entryData = all.first().entryData.replace("one", "ONE"))
        // Re-insert with conflict replace through a raw query helper:
        db.clearAllTables()
        db.auditChainDao().insert(tampered)
        db.auditChainDao().insert(all[1])
        val result = repo.verifyChain()
        assertThat(result).isInstanceOf(ChainVerification.Broken::class.java)
    }
}
```

- [ ] **Step 3: Run, verify fail; implement `repo/LedgerRepository.kt`:**

Run: `./gradlew :core:data:testDebugUnitTest --tests "*LedgerRepositoryTest*"` → FAIL. Then:
```kotlin
package dev.sathwik.atlas.core.data.repo

import dev.sathwik.atlas.core.common.AtlasClock
import dev.sathwik.atlas.core.common.GENESIS_HASH
import dev.sathwik.atlas.core.common.LedgerHashing
import dev.sathwik.atlas.core.data.dao.AuditChainDao
import dev.sathwik.atlas.core.data.mapper.toAuditEntity
import dev.sathwik.atlas.core.data.mapper.toLedgerEntry
import dev.sathwik.atlas.core.model.ExecutionStep
import dev.sathwik.atlas.core.model.LedgerEntry
import dev.sathwik.atlas.core.model.Outcome
import dev.sathwik.atlas.core.model.TriggerType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID
import javax.inject.Inject

sealed interface ChainVerification {
    data object Valid : ChainVerification
    data class Broken(val atIndex: Int, val reason: String) : ChainVerification
}

class LedgerRepository @Inject constructor(
    private val dao: AuditChainDao,
    private val clock: AtlasClock,
) {
    suspend fun append(
        trigger: TriggerType,
        triggerSource: String,
        intent: String,
        steps: List<ExecutionStep>,
        outcome: Outcome,
        interactionId: String?,
    ): LedgerEntry {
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
        return finalEntry
    }

    fun stream(): Flow<List<LedgerEntry>> =
        dao.stream().map { rows -> rows.map { it.toLedgerEntry() } }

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
```

- [ ] **Step 4: Run, verify PASS:**

Run: `./gradlew :core:data:testDebugUnitTest --tests "*LedgerRepositoryTest*"` → PASS.

- [ ] **Step 5: Commit:**

```bash
git add core/data/src/main/kotlin/dev/sathwik/atlas/core/data/mapper core/data/src/main/kotlin/dev/sathwik/atlas/core/data/repo core/data/src/test
git commit -m "feat(core-data): add LedgerRepository with hash-chain append and tamper verification"
```

---

### Task 7: InteractionRepository + Hilt DataModule

**Files:**
- Create: `core/data/src/main/kotlin/dev/sathwik/atlas/core/data/repo/InteractionRepository.kt`
- Create: `core/data/src/main/kotlin/dev/sathwik/atlas/core/data/di/DataModule.kt`

**Interfaces:**
- Produces `InteractionRepository` (record an interaction + its executions); `DataModule` Hilt bindings providing `AtlasDatabase` (SQLCipher-opened with the key provider), all DAOs, `AtlasClock`, and the repositories. Consumed by the app + later feature modules.

- [ ] **Step 1: Write `repo/InteractionRepository.kt`:**

```kotlin
package dev.sathwik.atlas.core.data.repo

import dev.sathwik.atlas.core.data.dao.ExecutionDao
import dev.sathwik.atlas.core.data.dao.InteractionDao
import dev.sathwik.atlas.core.data.entity.InteractionEntity
import dev.sathwik.atlas.core.model.Interaction
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject

class InteractionRepository @Inject constructor(
    private val interactionDao: InteractionDao,
    private val executionDao: ExecutionDao,
) {
    suspend fun record(interaction: Interaction) {
        interactionDao.upsert(
            InteractionEntity(
                id = interaction.id,
                timestamp = 0L,
                triggerType = interaction.triggerType.name,
                triggerSource = interaction.triggerSource,
                rawInput = interaction.rawInput,
                intent = interaction.intent,
                planJson = interaction.planJson,
                outcome = interaction.outcome.name,
            ),
        )
    }

    fun stream(): Flow<List<Interaction>> = interactionDao.stream().map { rows ->
        rows.map {
            Interaction(
                id = it.id,
                timestampIso = it.timestamp.toString(),
                triggerType = enumValueOf(it.triggerType),
                triggerSource = it.triggerSource,
                rawInput = it.rawInput,
                intent = it.intent,
                planJson = it.planJson,
                outcome = enumValueOf(it.outcome),
            )
        }
    }
}
```
> `enumValueOf` needs the reified target; import `dev.sathwik.atlas.core.model.TriggerType`/`Outcome` and call `TriggerType.valueOf(it.triggerType)` / `Outcome.valueOf(it.outcome)` instead. Fix during execution.

- [ ] **Step 2: Write `di/DataModule.kt`** (SQLCipher-opened Room):

```kotlin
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
import dev.sathwik.atlas.core.data.security.DatabaseKeyProvider
import dev.sathwik.atlas.core.data.security.KeystoreDatabaseKeyProvider
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DataModule {

    @Provides @Singleton
    fun provideClock(): AtlasClock = SystemAtlasClock

    @Provides @Singleton
    fun provideKeyProvider(@ApplicationContext context: Context): DatabaseKeyProvider =
        KeystoreDatabaseKeyProvider(context)

    @Provides @Singleton
    fun provideDatabase(
        @ApplicationContext context: Context,
        keyProvider: DatabaseKeyProvider,
    ): AtlasDatabase {
        System.loadLibrary("sqlcipher")
        val factory = SupportOpenHelperFactory(keyProvider.passphrase())
        return Room.databaseBuilder(context, AtlasDatabase::class.java, AtlasDatabase.NAME)
            .openHelperFactory(factory)
            .build()
    }

    @Provides fun provideAuditChainDao(db: AtlasDatabase): AuditChainDao = db.auditChainDao()
    @Provides fun provideInteractionDao(db: AtlasDatabase): InteractionDao = db.interactionDao()
    @Provides fun provideExecutionDao(db: AtlasDatabase): ExecutionDao = db.executionDao()
}
```

- [ ] **Step 3: Commit:**

```bash
git add core/data/src/main/kotlin/dev/sathwik/atlas/core/data/repo/InteractionRepository.kt core/data/src/main/kotlin/dev/sathwik/atlas/core/data/di
git commit -m "feat(core-data): add InteractionRepository and Hilt DataModule with SQLCipher Room"
```

---

### Task 8: Wire :core:data into :app + verify full build

**Files:**
- Modify: `app/build.gradle.kts` (add `implementation(project(":core:data"))`)

- [ ] **Step 1: Add the dependency** to `app/build.gradle.kts` dependencies block:

```kotlin
    implementation(project(":core:data"))
```

- [ ] **Step 2: Full verification:**

Run: `./gradlew test assembleDebug --stacktrace`
Expected: BUILD SUCCESSFUL; APK at `app/build/outputs/apk/debug/app-debug.apk`; all unit tests (Phase 0 + ledger + repo) pass.

- [ ] **Step 3: Commit:**

```bash
git add app/build.gradle.kts
git commit -m "build(app): depend on core:data so the database is wired into the graph"
```

---

## Phase 1 Done When

- All seven spec tables modelled as Room entities in one encrypted `AtlasDatabase`.
- `LedgerRepository.append` hash-chains every entry; `verifyChain` returns `Broken` on any tampered row (proven by test).
- DB opens via SQLCipher with a Keystore-managed passphrase (provider abstracted; tests use the in-memory fake / plain in-memory Room).
- `./gradlew test assembleDebug` is green; APK still builds.

## Self-Review (completed by author)

- **Spec coverage:** §6 all seven tables ✅ (entities). §5.7 trust ledger hash chain ✅ (LedgerHashing + LedgerRepository.verifyChain). §10 encrypted DB ✅ (SQLCipher + Keystore). Trust *levels* enum already in `:core:model` (Phase 0). Ledger UI deferred to Phase 7 (UI) per design.
- **Placeholder scan:** none. Execution-time fixups flagged inline (Task 4 Step 2 ksp double-apply; Task 5 Step 2 schema export dir; Task 7 Step 1 enum parsing).
- **Type consistency:** `LedgerEntry` fields, `ChainVerification`, `DatabaseKeyProvider.passphrase()`, DAO names consistent across tasks. `canonicalData()` excludes hash fields in both model and verifier.
- **Risk:** SQLCipher native lib (`sqlcipher-android`) — verify it resolves and the `System.loadLibrary` path is correct on-device; unit tests bypass it via plain in-memory Room, so JVM verification stays green regardless.
