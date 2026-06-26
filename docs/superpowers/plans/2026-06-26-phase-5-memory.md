# Phase 5 — Memory Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** A fully on-device personal-memory layer: read personal data sources (SMS first), embed each item with an on-device model, store it encrypted with an INT8 vector + a full-text keyword index, and answer hybrid (semantic + keyword) search queries — with per-source retention and a "forget" control. Zero cloud, zero account.

**Architecture:** Every device-only capability sits behind an interface with a `Fake*`/pure-Kotlin impl so the logic is JVM-unit-tested. `MemorySourceReader` (SMS via `ContentResolver`) yields `RawRecord`s; `Embedder` (ONNX Runtime + MiniLM-L6-v2) turns text into a 384-d L2-normalized vector; `Quantizer` packs it to INT8 bytes for the existing `memory_entries.embedding` column; `MemoryStore` wraps the Room `MemoryDao`; `MemoryIndexer` ties reader→embedder→store; `MemorySearchEngine` fuses in-Kotlin cosine (vector) and keyword scores, dedups, and ranks; `RetentionPolicy` computes per-source expiry and drives purges. The WordPiece tokenizer and all ranking/quantization math are pure Kotlin and unit-tested; only the ONNX session, `AudioRecord`-free `ContentResolver` read, and FTS DAO query are device-only (compile-verified).

**Tech Stack:** ONNX Runtime Mobile (`com.microsoft.onnxruntime:onnxruntime-android`), MiniLM-L6-v2 (provisioned to `filesDir`, not bundled), Room `@Fts4` external-content table (SQLCipher-compatible), Coroutines/Flow, Hilt, JUnit4 + Truth + coroutines-test.

## Global Constraints

- **Native Kotlin + Jetpack Compose**, Gradle multi-module + convention plugins (`build-logic`); namespace `dev.sathwik.atlas.*`.
- **Strictly on-device. ZERO cloud, zero account.** A capability that cannot run locally degrades/disables; it never phones home. No cloud embedding API.
- `minSdk 34`, `targetSdk 35`, `compileSdk 35`. Target device **Galaxy S23**.
- Hilt for DI; Room + SQLCipher for persistence (existing `:core:data`). Coroutines/Flow for async.
- **Dependency direction:** features → core, never core → feature. Reasoning never depends on actions.
- **Commits:** many small atomic commits, conventional prefixes (`feat:`/`build:`/`test:`/`docs:`), **no AI/Claude signature**. One logical change per commit.
- **Interface + Fake pattern:** every device-only API is an interface with a pure-Kotlin/`Fake*` impl in `src/test`; the real impl is compile-verified and runs on the S23.
- **Verify each task** with `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat <tasks> --console=plain` (no `clean` — Windows file-lock). Confirm new tests actually ran via `build/test-results/**/*.xml`, not just "BUILD SUCCESSFUL".

## Design notes / decisions (locked for this phase)

- **Embedding model:** MiniLM-L6-v2, output dim **384**, mean-pooled over tokens with the attention mask, then **L2-normalized** (so cosine == dot product).
- **Quantization:** fixed-scale INT8. `byte = round(x * 127)` clamped to `[-127, 127]`; `x ≈ byte / 127`. Stored as a 384-byte array in `memory_entries.embedding`. Round-trip error ≤ ~1/127 per component; cosine(orig, dequant) > 0.999 for normalized vectors.
- **Vector search:** cosine over de-quantized BLOBs, in Kotlin (`VectorRanker`). Chosen over `sqlite-vec` (fragile to bundle as a loadable extension under SQLCipher) — for a personal corpus an in-memory scan is fast and fully testable.
- **Keyword search:** Room `@Fts4` external-content virtual table (`memory_fts`) in `:core:data` is the device/MCP keyword index (real SQLite FTS, works under SQLCipher). The **hybrid ranking** in `MemorySearchEngine` uses a pure-Kotlin `KeywordScorer` (term-coverage) so the fusion logic is unit-tested. **FTS4, not FTS5:** Room exposes only `@Fts3`/`@Fts4` annotations (no FTS5 binding); FTS4 fully covers keyword search over personal text and keeps the schema Room-validated/compile-safe. This is the documented substitution for the spec's "FTS5".
- **Graceful degradation:** when the MiniLM model is absent, `Embedder.isAvailable()` is false and `embed()` returns `null`; the indexer still stores entries (with `embedding = null`) so **keyword search keeps working**. When `READ_SMS` is not granted, `SmsReader.read()` returns an empty list (no crash).
- **Hybrid score:** `score = ALPHA * semantic + (1 - ALPHA) * keyword`, `ALPHA = 0.6`. `semantic = (cosine + 1) / 2` ∈ [0,1]; `keyword` = distinct-query-terms-present / distinct-query-terms ∈ [0,1]. Entries with no embedding contribute `semantic = 0`.
- **Dedup:** results are de-duplicated by normalized content (lowercase, whitespace-collapsed); the highest-scoring hit per group is kept.

## File Structure

```
gradle/libs.versions.toml                                  + onnxruntime
settings.gradle.kts                                        + include(":feature:memory")

core/data/src/main/kotlin/.../core/data/
  entity/Entities.kt                                       + MemoryFtsEntity
  dao/Daos.kt                                              MemoryDao += searchKeyword/deleteExpired/deleteAll/count
  AtlasDatabase.kt                                         + MemoryFtsEntity, version 2
  di/DataModule.kt                                         + fallbackToDestructiveMigration()

feature/memory/build.gradle.kts
feature/memory/src/main/AndroidManifest.xml                READ_SMS
feature/memory/src/main/kotlin/.../feature/memory/
  SearchModels.kt          RawRecord, SearchHit
  MemorySourceReader.kt    Embedder.kt                     (interfaces)
  embed/EmbeddingMath.kt   embed/Quantizer.kt              [JVM-tested]
  search/KeywordScorer.kt  search/VectorRanker.kt          [JVM-tested]
  search/MemorySearchEngine.kt                             [JVM-tested]
  retention/RetentionPolicy.kt                             [JVM-tested]
  store/MemoryStore.kt                                     [JVM-tested w/ FakeMemoryDao]
  index/MemoryIndexer.kt                                   [JVM-tested]
  sms/SmsReader.kt                                         (device)
  onnx/WordPieceTokenizer.kt                               [JVM-tested]
  onnx/MiniLmModelProvider.kt   onnx/OnnxMiniLmEmbedder.kt (device)
  di/MemoryModule.kt
feature/memory/src/test/kotlin/.../feature/memory/
  Fakes.kt
  EmbeddingMathTest.kt  QuantizerTest.kt  WordPieceTokenizerTest.kt
  KeywordScorerTest.kt  VectorRankerTest.kt  MemorySearchEngineTest.kt
  RetentionPolicyTest.kt  MemoryStoreTest.kt  MemoryIndexerTest.kt
```

---

### Task 1: `:feature:memory` module skeleton + ONNX dep + interfaces + models

**Files:**
- Modify: `gradle/libs.versions.toml`
- Modify: `settings.gradle.kts:33` (after `include(":feature:voice")`)
- Create: `feature/memory/build.gradle.kts`
- Create: `feature/memory/src/main/AndroidManifest.xml`
- Create: `feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/SearchModels.kt`
- Create: `feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/MemorySourceReader.kt`
- Create: `feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/Embedder.kt`

**Interfaces:**
- Produces: `RawRecord(source, externalId, subject, content, timestampMillis, metadata)`, `SearchHit(id, source, externalId, subject, content, score)`, `interface MemorySourceReader { val source; suspend fun read(sinceMillis): List<RawRecord> }`, `interface Embedder { val dimension: Int; suspend fun isAvailable(): Boolean; suspend fun embed(text): FloatArray? }`.

- [ ] **Step 1: Catalog — add ONNX Runtime.** In `gradle/libs.versions.toml`, under `[versions]` after `vosk = "0.3.47"` add:
```toml
onnxruntime = "1.20.0"
```
Under `[libraries]` after the `vosk-android` line add:
```toml
onnxruntime-android = { group = "com.microsoft.onnxruntime", name = "onnxruntime-android", version.ref = "onnxruntime" }
```

- [ ] **Step 2: settings — include the module.** In `settings.gradle.kts`, after `include(":feature:voice")` add:
```kotlin
include(":feature:memory")
```

- [ ] **Step 3: build.gradle.kts.** Create `feature/memory/build.gradle.kts`:
```kotlin
plugins {
    alias(libs.plugins.atlas.android.library)
    alias(libs.plugins.atlas.hilt)
    alias(libs.plugins.kotlin.serialization)
}
android {
    namespace = "dev.sathwik.atlas.feature.memory"
}
dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.onnxruntime.android)
    testImplementation(libs.kotlinx.coroutines.test)
}
```

- [ ] **Step 4: Manifest.** Create `feature/memory/src/main/AndroidManifest.xml`:
```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-permission android:name="android.permission.READ_SMS" />
</manifest>
```

- [ ] **Step 5: Models.** Create `SearchModels.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory

import dev.sathwik.atlas.core.model.MemorySource

/** One raw item produced by a source reader, before embedding/indexing. */
data class RawRecord(
    val source: MemorySource,
    val externalId: String,
    val subject: String,
    val content: String,
    val timestampMillis: Long,
    val metadata: Map<String, String> = emptyMap(),
)

/** A ranked search result over indexed memory. */
data class SearchHit(
    val id: String,
    val source: MemorySource,
    val externalId: String,
    val subject: String,
    val content: String,
    val score: Double,
)
```

- [ ] **Step 6: Interfaces.** Create `MemorySourceReader.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory

import dev.sathwik.atlas.core.model.MemorySource

/** Reads personal data from one source into raw records. Device impls are permission-gated. */
interface MemorySourceReader {
    val source: MemorySource

    /** Records with timestamp strictly greater than [sinceMillis]; empty if the source is unavailable. */
    suspend fun read(sinceMillis: Long = 0L): List<RawRecord>
}
```
Create `Embedder.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory

/** Turns text into a fixed-length L2-normalized embedding. Degrades to null when unavailable. */
interface Embedder {
    val dimension: Int

    suspend fun isAvailable(): Boolean

    /** L2-normalized embedding of [text], or null if the model is not installed. */
    suspend fun embed(text: String): FloatArray?
}
```

- [ ] **Step 7: Verify the module configures and compiles.**
Run: `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat :feature:memory:compileDebugKotlin --console=plain`
Expected: `BUILD SUCCESSFUL` (proves the ONNX dep resolves and the module wires up). If `onnxruntime 1.20.0` fails to resolve, try `1.19.2` then `1.18.0` and update the catalog version.

- [ ] **Step 8: Commit (granular).**
```bash
git checkout -b phase-5-memory
git add gradle/libs.versions.toml
git commit -m "build: add onnxruntime-android to version catalog"
git add settings.gradle.kts feature/memory/build.gradle.kts feature/memory/src/main/AndroidManifest.xml
git commit -m "build: add :feature:memory module with READ_SMS manifest"
git add feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/SearchModels.kt feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/MemorySourceReader.kt feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/Embedder.kt
git commit -m "feat(memory): add RawRecord/SearchHit models and reader/embedder interfaces"
```

---

### Task 2: `:core:data` — FTS4 keyword index + memory DAO extensions

**Files:**
- Modify: `core/data/src/main/kotlin/dev/sathwik/atlas/core/data/entity/Entities.kt`
- Modify: `core/data/src/main/kotlin/dev/sathwik/atlas/core/data/dao/Daos.kt:67-80` (`MemoryDao`)
- Modify: `core/data/src/main/kotlin/dev/sathwik/atlas/core/data/AtlasDatabase.kt`
- Modify: `core/data/src/main/kotlin/dev/sathwik/atlas/core/data/di/DataModule.kt:46-49`

**Interfaces:**
- Produces: `MemoryDao.searchKeyword(query): List<MemoryEntryEntity>`, `MemoryDao.deleteExpired(now): Int`, `MemoryDao.deleteAll()`, `MemoryDao.count(): Int`. (Used by `MemoryStore` in Task 7.)

- [ ] **Step 1: FTS entity.** In `entity/Entities.kt`, add the imports at the top:
```kotlin
import androidx.room.Fts4
```
and append at the end of the file:
```kotlin
/** External-content FTS4 mirror of memory_entries for keyword search (shares rowid). */
@Fts4(contentEntity = MemoryEntryEntity::class)
@Entity(tableName = "memory_fts")
data class MemoryFtsEntity(
    val subject: String,
    val content: String,
)
```

- [ ] **Step 2: DAO methods.** In `dao/Daos.kt`, replace the `MemoryDao` interface body (lines 67-80) by adding these methods inside it (keep existing `upsert`, `bySource`, `deleteSource`, `all`):
```kotlin
    @Query(
        "SELECT * FROM memory_entries WHERE rowid IN " +
            "(SELECT rowid FROM memory_fts WHERE memory_fts MATCH :query)",
    )
    suspend fun searchKeyword(query: String): List<MemoryEntryEntity>

    @Query("DELETE FROM memory_entries WHERE retentionExpiresAt IS NOT NULL AND retentionExpiresAt <= :now")
    suspend fun deleteExpired(now: Long): Int

    @Query("DELETE FROM memory_entries")
    suspend fun deleteAll()

    @Query("SELECT COUNT(*) FROM memory_entries")
    suspend fun count(): Int
```

- [ ] **Step 3: Register entity + bump version.** In `AtlasDatabase.kt`, add the import:
```kotlin
import dev.sathwik.atlas.core.data.entity.MemoryFtsEntity
```
add `MemoryFtsEntity::class,` to the `entities = [ ... ]` list (after `MemoryEntryEntity::class,`), and change `version = 1,` to `version = 2,`.

- [ ] **Step 4: Destructive migration (pre-release dev DB).** In `di/DataModule.kt`, in `provideDatabase`, change the builder so an old on-device v1 DB is rebuilt instead of crashing:
```kotlin
        return Room.databaseBuilder(context, AtlasDatabase::class.java, AtlasDatabase.NAME)
            .openHelperFactory(factory)
            .fallbackToDestructiveMigration()
            .build()
```

- [ ] **Step 5: Verify `:core:data` compiles (Room/KSP validates the FTS schema + queries) and existing tests still pass.**
Run: `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat :core:data:test :core:data:compileDebugKotlin --console=plain`
Expected: `BUILD SUCCESSFUL`; `LedgerRepositoryTest` still green. (Room compiling the `MATCH` query against `memory_fts` proves the FTS wiring.)

- [ ] **Step 6: Commit (granular).**
```bash
git add core/data/src/main/kotlin/dev/sathwik/atlas/core/data/entity/Entities.kt core/data/src/main/kotlin/dev/sathwik/atlas/core/data/AtlasDatabase.kt
git commit -m "feat(data): add FTS4 memory_fts keyword index entity"
git add core/data/src/main/kotlin/dev/sathwik/atlas/core/data/dao/Daos.kt
git commit -m "feat(data): add keyword/retention/count queries to MemoryDao"
git add core/data/src/main/kotlin/dev/sathwik/atlas/core/data/di/DataModule.kt
git commit -m "build(data): bump DB to v2 with destructive fallback for the FTS schema"
```

---

### Task 3: Embedding math + INT8 quantizer (TDD)

**Files:**
- Create: `feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/embed/EmbeddingMath.kt`
- Create: `feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/embed/Quantizer.kt`
- Create: `feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/EmbeddingMathTest.kt`
- Create: `feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/QuantizerTest.kt`

**Interfaces:**
- Produces: `EmbeddingMath.meanPool(tokens, mask): FloatArray`, `EmbeddingMath.l2Normalize(v): FloatArray`, `EmbeddingMath.cosine(a, b): Float`; `Quantizer.quantize(v): ByteArray`, `Quantizer.dequantize(b): FloatArray`.

- [ ] **Step 1: Write the failing tests.** Create `EmbeddingMathTest.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.feature.memory.embed.EmbeddingMath
import org.junit.Test
import kotlin.math.sqrt

class EmbeddingMathTest {
    @Test fun `meanPool averages only masked-in token rows`() {
        val tokens = arrayOf(
            floatArrayOf(1f, 1f),
            floatArrayOf(3f, 3f),
            floatArrayOf(99f, 99f), // masked out
        )
        val pooled = EmbeddingMath.meanPool(tokens, intArrayOf(1, 1, 0))
        assertThat(pooled.toList()).containsExactly(2f, 2f).inOrder()
    }

    @Test fun `l2Normalize yields unit length`() {
        val n = EmbeddingMath.l2Normalize(floatArrayOf(3f, 4f))
        assertThat(n[0]).isWithin(1e-5f).of(0.6f)
        assertThat(n[1]).isWithin(1e-5f).of(0.8f)
        val len = sqrt((n[0] * n[0] + n[1] * n[1]).toDouble())
        assertThat(len).isWithin(1e-5).of(1.0)
    }

    @Test fun `cosine is 1 for identical and 0 for orthogonal`() {
        val a = EmbeddingMath.l2Normalize(floatArrayOf(1f, 2f, 3f))
        assertThat(EmbeddingMath.cosine(a, a)).isWithin(1e-5f).of(1f)
        assertThat(EmbeddingMath.cosine(floatArrayOf(1f, 0f), floatArrayOf(0f, 1f)))
            .isWithin(1e-5f).of(0f)
    }
}
```
Create `QuantizerTest.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.feature.memory.embed.EmbeddingMath
import dev.sathwik.atlas.feature.memory.embed.Quantizer
import org.junit.Test

class QuantizerTest {
    @Test fun `quantize produces one byte per component`() {
        val bytes = Quantizer.quantize(floatArrayOf(0f, 0.5f, -0.5f, 1f))
        assertThat(bytes.size).isEqualTo(4)
    }

    @Test fun `round trip preserves direction within tolerance`() {
        val v = EmbeddingMath.l2Normalize(FloatArray(64) { (it % 7) - 3f })
        val back = Quantizer.dequantize(Quantizer.quantize(v))
        // cosine of original vs de-quantized stays very high
        assertThat(EmbeddingMath.cosine(v, EmbeddingMath.l2Normalize(back))).isGreaterThan(0.999f)
    }

    @Test fun `values are clamped to the signed-127 range`() {
        val bytes = Quantizer.quantize(floatArrayOf(5f, -5f))
        assertThat(bytes[0].toInt()).isEqualTo(127)
        assertThat(bytes[1].toInt()).isEqualTo(-127)
    }
}
```

- [ ] **Step 2: Run tests to verify they fail.**
Run: `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat :feature:memory:testDebugUnitTest --console=plain`
Expected: FAIL (unresolved `EmbeddingMath` / `Quantizer`).

- [ ] **Step 3: Implement.** Create `embed/EmbeddingMath.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory.embed

import kotlin.math.sqrt

/** Pure-Kotlin embedding math: mean pooling, L2 normalization, cosine similarity. */
object EmbeddingMath {

    /** Mean of the token rows where [mask] == 1. Returns zeros if nothing is masked in. */
    fun meanPool(tokens: Array<FloatArray>, mask: IntArray): FloatArray {
        val dim = tokens.firstOrNull()?.size ?: 0
        val out = FloatArray(dim)
        var kept = 0
        for (i in tokens.indices) {
            if (mask.getOrElse(i) { 0 } == 0) continue
            kept++
            val row = tokens[i]
            for (d in 0 until dim) out[d] += row[d]
        }
        if (kept > 0) for (d in 0 until dim) out[d] /= kept
        return out
    }

    /** Scale [v] to unit L2 length. A zero vector is returned unchanged. */
    fun l2Normalize(v: FloatArray): FloatArray {
        var sum = 0.0
        for (x in v) sum += x.toDouble() * x
        val norm = sqrt(sum)
        if (norm == 0.0) return v.copyOf()
        return FloatArray(v.size) { (v[it] / norm).toFloat() }
    }

    /** Cosine similarity. Equals the dot product when both inputs are L2-normalized. */
    fun cosine(a: FloatArray, b: FloatArray): Float {
        val n = minOf(a.size, b.size)
        var dot = 0.0
        var na = 0.0
        var nb = 0.0
        for (i in 0 until n) {
            dot += a[i].toDouble() * b[i]
            na += a[i].toDouble() * a[i]
            nb += b[i].toDouble() * b[i]
        }
        if (na == 0.0 || nb == 0.0) return 0f
        return (dot / (sqrt(na) * sqrt(nb))).toFloat()
    }
}
```
Create `embed/Quantizer.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory.embed

import kotlin.math.roundToInt

/** Fixed-scale INT8 (de)quantization of embeddings: byte = round(x * 127), clamped to [-127, 127]. */
object Quantizer {
    private const val SCALE = 127f

    fun quantize(v: FloatArray): ByteArray =
        ByteArray(v.size) { (v[it] * SCALE).roundToInt().coerceIn(-127, 127).toByte() }

    fun dequantize(b: ByteArray): FloatArray =
        FloatArray(b.size) { b[it].toInt() / SCALE }
}
```

- [ ] **Step 4: Run tests to verify they pass.**
Run: `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat :feature:memory:testDebugUnitTest --console=plain`
Expected: PASS. Confirm `feature/memory/build/test-results/testDebugUnitTest/*.xml` lists `EmbeddingMathTest` (3) + `QuantizerTest` (3).

- [ ] **Step 5: Commit.**
```bash
git add feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/embed feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/EmbeddingMathTest.kt feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/QuantizerTest.kt
git commit -m "feat(memory): add embedding math and INT8 quantizer with tests"
```

---

### Task 4: WordPiece tokenizer (TDD)

**Files:**
- Create: `feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/onnx/WordPieceTokenizer.kt`
- Create: `feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/WordPieceTokenizerTest.kt`

**Interfaces:**
- Produces: `class WordPieceTokenizer(vocab: Map<String, Int>, maxLen: Int = 128)` with `data class Encoding(val ids: LongArray, val mask: LongArray)` and `fun encode(text: String): Encoding`. (Used by `OnnxMiniLmEmbedder` in Task 9.)

- [ ] **Step 1: Write the failing test.** Create `WordPieceTokenizerTest.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.feature.memory.onnx.WordPieceTokenizer
import org.junit.Test

class WordPieceTokenizerTest {
    // ids: [PAD]=0 [UNK]=1 [CLS]=2 [SEP]=3 hello=4 world=5 play=6 ##ing=7 ##s=8 dosa=9
    private val vocab = mapOf(
        "[PAD]" to 0, "[UNK]" to 1, "[CLS]" to 2, "[SEP]" to 3,
        "hello" to 4, "world" to 5, "play" to 6, "##ing" to 7, "##s" to 8, "dosa" to 9,
    )
    private val tok = WordPieceTokenizer(vocab, maxLen = 16)

    @Test fun `wraps tokens with CLS and SEP`() {
        val e = tok.encode("hello world")
        assertThat(e.ids.toList()).containsExactly(2L, 4L, 5L, 3L).inOrder()
        assertThat(e.mask.toList()).containsExactly(1L, 1L, 1L, 1L).inOrder()
    }

    @Test fun `splits a word into greedy wordpieces`() {
        val e = tok.encode("playing")
        assertThat(e.ids.toList()).containsExactly(2L, 6L, 7L, 3L).inOrder()
    }

    @Test fun `is uncased and strips punctuation`() {
        val e = tok.encode("Hello, DOSA!")
        assertThat(e.ids.toList()).containsExactly(2L, 4L, 9L, 3L).inOrder()
    }

    @Test fun `unknown words map to UNK`() {
        val e = tok.encode("zzz")
        assertThat(e.ids.toList()).containsExactly(2L, 1L, 3L).inOrder()
    }

    @Test fun `truncates to maxLen including special tokens`() {
        val small = WordPieceTokenizer(vocab, maxLen = 3)
        val e = small.encode("hello world dosa")
        // [CLS] hello [SEP] == 3 tokens
        assertThat(e.ids.toList()).containsExactly(2L, 4L, 3L).inOrder()
    }
}
```

- [ ] **Step 2: Run to verify it fails.**
Run: `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat :feature:memory:testDebugUnitTest --tests "*WordPieceTokenizerTest*" --console=plain`
Expected: FAIL (unresolved `WordPieceTokenizer`).

- [ ] **Step 3: Implement.** Create `onnx/WordPieceTokenizer.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory.onnx

/** Minimal BERT-style uncased WordPiece tokenizer (greedy longest-match) for MiniLM. */
class WordPieceTokenizer(
    private val vocab: Map<String, Int>,
    private val maxLen: Int = 128,
) {
    data class Encoding(val ids: LongArray, val mask: LongArray)

    private val unk = vocab["[UNK]"] ?: 1
    private val cls = vocab["[CLS]"] ?: 2
    private val sep = vocab["[SEP]"] ?: 3

    fun encode(text: String): Encoding {
        val budget = maxLen - 2 // reserve [CLS]/[SEP]
        val pieces = ArrayList<Int>()
        for (word in basicTokenize(text)) {
            if (pieces.size >= budget) break
            for (id in wordPieces(word)) {
                if (pieces.size >= budget) break
                pieces.add(id)
            }
        }
        val ids = ArrayList<Long>(pieces.size + 2)
        ids.add(cls.toLong())
        pieces.forEach { ids.add(it.toLong()) }
        ids.add(sep.toLong())
        val arr = ids.toLongArray()
        return Encoding(arr, LongArray(arr.size) { 1L })
    }

    /** Lowercase, then split on whitespace and punctuation (punctuation is dropped). */
    private fun basicTokenize(text: String): List<String> =
        text.lowercase()
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("")
            .split(' ')
            .filter { it.isNotEmpty() }

    /** Greedy longest-match WordPiece over a single word; [UNK] if any piece is unmatched. */
    private fun wordPieces(word: String): List<Int> {
        val out = ArrayList<Int>()
        var start = 0
        while (start < word.length) {
            var end = word.length
            var matched: Int? = null
            while (start < end) {
                val sub = (if (start > 0) "##" else "") + word.substring(start, end)
                val id = vocab[sub]
                if (id != null) {
                    matched = id
                    break
                }
                end--
            }
            if (matched == null) return listOf(unk)
            out.add(matched)
            start = end
        }
        return out
    }
}
```

- [ ] **Step 4: Run to verify it passes.**
Run: `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat :feature:memory:testDebugUnitTest --tests "*WordPieceTokenizerTest*" --console=plain`
Expected: PASS (5 tests). Confirm in the XML.

- [ ] **Step 5: Commit.**
```bash
git add feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/onnx/WordPieceTokenizer.kt feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/WordPieceTokenizerTest.kt
git commit -m "feat(memory): add WordPiece tokenizer with tests"
```

---

### Task 5: Keyword scorer + vector ranker (TDD)

**Files:**
- Create: `feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/search/KeywordScorer.kt`
- Create: `feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/search/VectorRanker.kt`
- Create: `feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/KeywordScorerTest.kt`
- Create: `feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/VectorRankerTest.kt`

**Interfaces:**
- Produces: `KeywordScorer.tokenize(text): List<String>`, `KeywordScorer.score(query, content): Double`; `VectorRanker.semantic(query, embedding): Double` (maps cosine → [0,1]; 0.0 when embedding is null). (Used by `MemorySearchEngine` in Task 6.)

- [ ] **Step 1: Write the failing tests.** Create `KeywordScorerTest.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.feature.memory.search.KeywordScorer
import org.junit.Test

class KeywordScorerTest {
    @Test fun `tokenize is lowercase and punctuation-free`() {
        assertThat(KeywordScorer.tokenize("Order my Dosa!"))
            .containsExactly("order", "my", "dosa").inOrder()
    }

    @Test fun `full term coverage scores 1`() {
        assertThat(KeywordScorer.score("dosa order", "please order a dosa")).isEqualTo(1.0)
    }

    @Test fun `partial coverage is proportional`() {
        // 1 of 2 distinct query terms present
        assertThat(KeywordScorer.score("dosa pizza", "order a dosa")).isWithin(1e-9).of(0.5)
    }

    @Test fun `no overlap scores 0`() {
        assertThat(KeywordScorer.score("pizza", "order a dosa")).isEqualTo(0.0)
    }

    @Test fun `empty query scores 0`() {
        assertThat(KeywordScorer.score("", "anything")).isEqualTo(0.0)
    }
}
```
Create `VectorRankerTest.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.feature.memory.embed.EmbeddingMath
import dev.sathwik.atlas.feature.memory.search.VectorRanker
import org.junit.Test

class VectorRankerTest {
    @Test fun `identical vectors score 1`() {
        val v = EmbeddingMath.l2Normalize(floatArrayOf(1f, 2f, 3f))
        assertThat(VectorRanker.semantic(v, v)).isWithin(1e-6).of(1.0)
    }

    @Test fun `opposite vectors score 0`() {
        val a = floatArrayOf(1f, 0f)
        val b = floatArrayOf(-1f, 0f)
        assertThat(VectorRanker.semantic(a, b)).isWithin(1e-6).of(0.0)
    }

    @Test fun `null embedding scores 0`() {
        assertThat(VectorRanker.semantic(floatArrayOf(1f, 0f), null)).isEqualTo(0.0)
    }
}
```

- [ ] **Step 2: Run to verify they fail.**
Run: `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat :feature:memory:testDebugUnitTest --tests "*KeywordScorerTest*" --tests "*VectorRankerTest*" --console=plain`
Expected: FAIL (unresolved references).

- [ ] **Step 3: Implement.** Create `search/KeywordScorer.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory.search

/** Term-coverage keyword relevance: fraction of distinct query terms present in the content. */
object KeywordScorer {

    fun tokenize(text: String): List<String> =
        text.lowercase()
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("")
            .split(' ')
            .filter { it.isNotEmpty() }

    /** 0.0 when the query is empty; else (distinct query terms found) / (distinct query terms). */
    fun score(query: String, content: String): Double {
        val terms = tokenize(query).toSet()
        if (terms.isEmpty()) return 0.0
        val haystack = tokenize(content).toSet()
        val hits = terms.count { it in haystack }
        return hits.toDouble() / terms.size
    }
}
```
Create `search/VectorRanker.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory.search

import dev.sathwik.atlas.feature.memory.embed.EmbeddingMath

/** Maps a cosine similarity to a [0,1] semantic score. Missing embeddings score 0. */
object VectorRanker {
    fun semantic(query: FloatArray, embedding: FloatArray?): Double {
        if (embedding == null) return 0.0
        val cos = EmbeddingMath.cosine(query, embedding).toDouble()
        return ((cos + 1.0) / 2.0).coerceIn(0.0, 1.0)
    }
}
```

- [ ] **Step 4: Run to verify they pass.**
Run: `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat :feature:memory:testDebugUnitTest --tests "*KeywordScorerTest*" --tests "*VectorRankerTest*" --console=plain`
Expected: PASS (5 + 3). Confirm in the XML.

- [ ] **Step 5: Commit.**
```bash
git add feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/search/KeywordScorer.kt feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/search/VectorRanker.kt feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/KeywordScorerTest.kt feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/VectorRankerTest.kt
git commit -m "feat(memory): add keyword scorer and vector ranker with tests"
```

---

### Task 6: MemorySearchEngine — hybrid fusion + dedup (TDD)

**Files:**
- Create: `feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/Fakes.kt`
- Create: `feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/search/MemorySearchEngine.kt`
- Create: `feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/MemorySearchEngineTest.kt`

**Interfaces:**
- Consumes: `Embedder` (Task 1), `KeywordScorer`/`VectorRanker` (Task 5), `Quantizer` (Task 3), `MemoryEntryEntity` (`:core:data`).
- Produces: `class MemorySearchEngine(embedder: Embedder, alpha: Double = 0.6)` with `suspend fun search(query: String, candidates: List<MemoryEntryEntity>, topK: Int = 10): List<SearchHit>`. `FakeEmbedder` test double.

- [ ] **Step 1: Write the fake.** Create `Fakes.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory

import dev.sathwik.atlas.feature.memory.embed.EmbeddingMath

/**
 * Deterministic embedder for tests: bag-of-words over a tiny fixed vocabulary, L2-normalized.
 * Texts sharing words get higher cosine similarity, so ranking is meaningful without a model.
 */
class FakeEmbedder(
    private val vocab: List<String> = listOf("dosa", "order", "pizza", "meeting", "pay", "rent"),
    override val dimension: Int = 6,
    private val available: Boolean = true,
) : Embedder {
    override suspend fun isAvailable(): Boolean = available
    override suspend fun embed(text: String): FloatArray? {
        if (!available) return null
        val words = text.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }
        val v = FloatArray(dimension)
        for (i in vocab.indices) v[i] = words.count { it == vocab[i] }.toFloat()
        return EmbeddingMath.l2Normalize(v)
    }
}
```

- [ ] **Step 2: Write the failing test.** Create `MemorySearchEngineTest.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.core.data.entity.MemoryEntryEntity
import dev.sathwik.atlas.feature.memory.embed.Quantizer
import dev.sathwik.atlas.feature.memory.search.MemorySearchEngine
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.runTest
import org.junit.Test

class MemorySearchEngineTest {
    private val embedder = FakeEmbedder()

    private fun entry(id: String, content: String): MemoryEntryEntity = runBlocking {
        val emb = embedder.embed(content)!!
        MemoryEntryEntity(
            id = id, source = "SMS", externalId = id, subject = "", content = content,
            metadataJson = "{}", embedding = Quantizer.quantize(emb),
            indexedAt = 0L, retentionExpiresAt = null,
        )
    }

    @Test fun `ranks the semantically and lexically relevant entry first`() = runTest {
        val engine = MemorySearchEngine(embedder)
        val candidates = listOf(
            entry("a", "pay the rent today"),
            entry("b", "order a dosa for dinner"),
            entry("c", "team meeting at noon"),
        )
        val hits = engine.search("order dosa", candidates)
        assertThat(hits.first().externalId).isEqualTo("b")
    }

    @Test fun `dedups near-identical content keeping the best`() = runTest {
        val engine = MemorySearchEngine(embedder)
        val candidates = listOf(
            entry("a", "order a dosa"),
            entry("b", "Order a DOSA"), // same normalized content
        )
        val hits = engine.search("dosa", candidates)
        assertThat(hits).hasSize(1)
    }

    @Test fun `keyword-only still ranks when embeddings are absent`() = runTest {
        val engine = MemorySearchEngine(FakeEmbedder(available = false))
        val candidates = listOf(
            MemoryEntryEntity("a", "SMS", "a", "", "order a dosa", "{}", null, 0L, null),
            MemoryEntryEntity("b", "SMS", "b", "", "pay the rent", "{}", null, 0L, null),
        )
        val hits = engine.search("dosa", candidates)
        assertThat(hits.first().externalId).isEqualTo("a")
    }

    @Test fun `respects topK`() = runTest {
        val engine = MemorySearchEngine(embedder)
        val candidates = (1..5).map { entry("e$it", "order dosa number $it") }
        assertThat(engine.search("dosa", candidates, topK = 2)).hasSize(2)
    }
}
```

- [ ] **Step 3: Run to verify it fails.**
Run: `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat :feature:memory:testDebugUnitTest --tests "*MemorySearchEngineTest*" --console=plain`
Expected: FAIL (unresolved `MemorySearchEngine`).

- [ ] **Step 4: Implement.** Create `search/MemorySearchEngine.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory.search

import dev.sathwik.atlas.core.data.entity.MemoryEntryEntity
import dev.sathwik.atlas.core.model.MemorySource
import dev.sathwik.atlas.feature.memory.Embedder
import dev.sathwik.atlas.feature.memory.SearchHit
import dev.sathwik.atlas.feature.memory.embed.Quantizer

/** Fuses semantic (cosine) and keyword (term-coverage) scores, dedups, and ranks. */
class MemorySearchEngine(
    private val embedder: Embedder,
    private val alpha: Double = 0.6,
) {
    suspend fun search(
        query: String,
        candidates: List<MemoryEntryEntity>,
        topK: Int = 10,
    ): List<SearchHit> {
        val queryVec = embedder.embed(query)
        val scored = candidates.map { e ->
            val semantic = VectorRanker.semantic(
                queryVec ?: FloatArray(0),
                e.embedding?.let { Quantizer.dequantize(it) },
            )
            val keyword = KeywordScorer.score(query, "${e.subject} ${e.content}")
            val score = alpha * semantic + (1 - alpha) * keyword
            SearchHit(
                id = e.id,
                source = runCatching { MemorySource.valueOf(e.source) }.getOrDefault(MemorySource.SMS),
                externalId = e.externalId,
                subject = e.subject,
                content = e.content,
                score = score,
            )
        }
        return scored
            .filter { it.score > 0.0 }
            .groupBy { normalize(it.content) }
            .map { (_, group) -> group.maxBy { it.score } }
            .sortedByDescending { it.score }
            .take(topK)
    }

    private fun normalize(text: String): String =
        text.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }.joinToString(" ")
}
```

- [ ] **Step 5: Run to verify it passes.**
Run: `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat :feature:memory:testDebugUnitTest --tests "*MemorySearchEngineTest*" --console=plain`
Expected: PASS (4 tests). Confirm in the XML.

- [ ] **Step 6: Commit.**
```bash
git add feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/Fakes.kt feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/search/MemorySearchEngine.kt feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/MemorySearchEngineTest.kt
git commit -m "feat(memory): add hybrid search engine with fusion and dedup tests"
```

---

### Task 7: RetentionPolicy + MemoryStore (TDD)

**Files:**
- Create: `feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/retention/RetentionPolicy.kt`
- Create: `feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/store/MemoryStore.kt`
- Create: `feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/RetentionPolicyTest.kt`
- Create: `feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/MemoryStoreTest.kt`
- Modify: `feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/Fakes.kt` (add `FakeMemoryDao`)

**Interfaces:**
- Consumes: `MemoryDao` (`:core:data`), `MemorySource` (`:core:model`).
- Produces: `RetentionPolicy(perSource, default)` with `fun expiryFor(source, indexedAtMillis): Long?`; `MemoryStore(dao)` with `suspend fun upsert(record, embedding, indexedAt, expiresAt)`, `suspend fun all(): List<MemoryEntryEntity>`, `suspend fun bySource(source): List<MemoryEntryEntity>`, `suspend fun keywordSearch(query): List<MemoryEntryEntity>`, `suspend fun forget(source)`, `suspend fun forgetAll()`, `suspend fun purgeExpired(now): Int`, `suspend fun count(): Int`.

- [ ] **Step 1: Add `FakeMemoryDao` to `Fakes.kt`.** Append:
```kotlin
import dev.sathwik.atlas.core.data.dao.MemoryDao
import dev.sathwik.atlas.core.data.entity.MemoryEntryEntity

/** In-memory MemoryDao for JVM tests (keyword search is a naive substring match). */
class FakeMemoryDao : MemoryDao {
    val rows = mutableMapOf<String, MemoryEntryEntity>()

    override suspend fun upsert(entity: MemoryEntryEntity) { rows[entity.id] = entity }
    override suspend fun bySource(source: String): List<MemoryEntryEntity> =
        rows.values.filter { it.source == source }.sortedByDescending { it.indexedAt }
    override suspend fun deleteSource(source: String) { rows.values.removeAll { it.source == source } }
    override suspend fun all(): List<MemoryEntryEntity> = rows.values.toList()
    override suspend fun searchKeyword(query: String): List<MemoryEntryEntity> =
        rows.values.filter { r -> query.split(' ').any { r.content.contains(it, ignoreCase = true) } }
    override suspend fun deleteExpired(now: Long): Int {
        val gone = rows.values.filter { it.retentionExpiresAt != null && it.retentionExpiresAt!! <= now }
        gone.forEach { rows.remove(it.id) }
        return gone.size
    }
    override suspend fun deleteAll() { rows.clear() }
    override suspend fun count(): Int = rows.size
}
```
> Note: `rows.values.removeAll {…}` requires `rows` iteration to mutate the backing map; use `rows.values.toList().forEach { if (pred) rows.remove(it.id) }` if the one-liner fails to compile. Adjust during execution.

- [ ] **Step 2: Write the failing tests.** Create `RetentionPolicyTest.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.core.model.MemorySource
import dev.sathwik.atlas.feature.memory.retention.RetentionPolicy
import org.junit.Test
import java.time.Duration

class RetentionPolicyTest {
    @Test fun `per-source duration sets expiry`() {
        val policy = RetentionPolicy(
            perSource = mapOf(MemorySource.SMS to Duration.ofDays(30)),
            default = null,
        )
        val expiry = policy.expiryFor(MemorySource.SMS, indexedAtMillis = 1_000L)
        assertThat(expiry).isEqualTo(1_000L + Duration.ofDays(30).toMillis())
    }

    @Test fun `falls back to default duration`() {
        val policy = RetentionPolicy(perSource = emptyMap(), default = Duration.ofDays(7))
        assertThat(policy.expiryFor(MemorySource.GMAIL, 0L))
            .isEqualTo(Duration.ofDays(7).toMillis())
    }

    @Test fun `null default means keep forever`() {
        val policy = RetentionPolicy(perSource = emptyMap(), default = null)
        assertThat(policy.expiryFor(MemorySource.SMS, 0L)).isNull()
    }
}
```
Create `MemoryStoreTest.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.core.model.MemorySource
import dev.sathwik.atlas.feature.memory.store.MemoryStore
import kotlinx.coroutines.test.runTest
import org.junit.Test

class MemoryStoreTest {
    private fun record(id: String, content: String, src: MemorySource = MemorySource.SMS) =
        RawRecord(src, id, "subject", content, timestampMillis = 0L)

    @Test fun `upsert then read back by source`() = runTest {
        val store = MemoryStore(FakeMemoryDao())
        store.upsert(record("1", "hello"), embedding = byteArrayOf(1, 2), indexedAt = 5L, expiresAt = null)
        val rows = store.bySource(MemorySource.SMS)
        assertThat(rows).hasSize(1)
        assertThat(rows.first().content).isEqualTo("hello")
        assertThat(rows.first().embedding).isEqualTo(byteArrayOf(1, 2))
    }

    @Test fun `forget removes a single source only`() = runTest {
        val store = MemoryStore(FakeMemoryDao())
        store.upsert(record("1", "a", MemorySource.SMS), null, 0L, null)
        store.upsert(record("2", "b", MemorySource.GMAIL), null, 0L, null)
        store.forget(MemorySource.SMS)
        assertThat(store.bySource(MemorySource.SMS)).isEmpty()
        assertThat(store.bySource(MemorySource.GMAIL)).hasSize(1)
    }

    @Test fun `forgetAll clears everything`() = runTest {
        val store = MemoryStore(FakeMemoryDao())
        store.upsert(record("1", "a"), null, 0L, null)
        store.forgetAll()
        assertThat(store.count()).isEqualTo(0)
    }

    @Test fun `purgeExpired drops only past-expiry rows`() = runTest {
        val store = MemoryStore(FakeMemoryDao())
        store.upsert(record("1", "old"), null, 0L, expiresAt = 100L)
        store.upsert(record("2", "live"), null, 0L, expiresAt = 10_000L)
        store.upsert(record("3", "forever"), null, 0L, expiresAt = null)
        val removed = store.purgeExpired(now = 1_000L)
        assertThat(removed).isEqualTo(1)
        assertThat(store.count()).isEqualTo(2)
    }
}
```

- [ ] **Step 3: Run to verify they fail.**
Run: `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat :feature:memory:testDebugUnitTest --tests "*RetentionPolicyTest*" --tests "*MemoryStoreTest*" --console=plain`
Expected: FAIL (unresolved `RetentionPolicy` / `MemoryStore`).

- [ ] **Step 4: Implement.** Create `retention/RetentionPolicy.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory.retention

import dev.sathwik.atlas.core.model.MemorySource
import java.time.Duration

/** Per-source retention windows. A null duration (and null default) means "keep forever". */
class RetentionPolicy(
    private val perSource: Map<MemorySource, Duration>,
    private val default: Duration?,
) {
    /** Epoch-millis at which an item indexed at [indexedAtMillis] expires, or null to keep forever. */
    fun expiryFor(source: MemorySource, indexedAtMillis: Long): Long? {
        val window = perSource[source] ?: default ?: return null
        return indexedAtMillis + window.toMillis()
    }

    companion object {
        /** Sensible defaults: keep SMS 1 year, everything else 90 days. */
        val DEFAULT = RetentionPolicy(
            perSource = mapOf(MemorySource.SMS to Duration.ofDays(365)),
            default = Duration.ofDays(90),
        )
    }
}
```
Create `store/MemoryStore.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory.store

import dev.sathwik.atlas.core.data.dao.MemoryDao
import dev.sathwik.atlas.core.data.entity.MemoryEntryEntity
import dev.sathwik.atlas.core.model.MemorySource
import dev.sathwik.atlas.feature.memory.RawRecord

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
            ),
        )
    }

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
```

- [ ] **Step 5: Run to verify they pass.**
Run: `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat :feature:memory:testDebugUnitTest --tests "*RetentionPolicyTest*" --tests "*MemoryStoreTest*" --console=plain`
Expected: PASS (3 + 4). Confirm in the XML.

- [ ] **Step 6: Commit.**
```bash
git add feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/retention/RetentionPolicy.kt feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/RetentionPolicyTest.kt
git commit -m "feat(memory): add per-source retention policy with tests"
git add feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/store/MemoryStore.kt feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/MemoryStoreTest.kt feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/Fakes.kt
git commit -m "feat(memory): add MemoryStore over MemoryDao with forget/purge tests"
```

---

### Task 8: MemoryIndexer — reader → embed → store (TDD)

**Files:**
- Create: `feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/index/MemoryIndexer.kt`
- Create: `feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/MemoryIndexerTest.kt`
- Modify: `feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/Fakes.kt` (add `FakeSourceReader`)

**Interfaces:**
- Consumes: `MemorySourceReader`, `Embedder`, `MemoryStore`, `RetentionPolicy`, `Quantizer`, `AtlasClock` (`:core:common`).
- Produces: `MemoryIndexer(readers, embedder, store, policy, clock)` with `suspend fun indexAll(): Int` and `suspend fun index(reader): Int` (returns number of records stored).

- [ ] **Step 1: Add `FakeSourceReader` to `Fakes.kt`.** Append:
```kotlin
import dev.sathwik.atlas.core.model.MemorySource

class FakeSourceReader(
    override val source: MemorySource,
    private val records: List<RawRecord>,
) : MemorySourceReader {
    override suspend fun read(sinceMillis: Long): List<RawRecord> =
        records.filter { it.timestampMillis > sinceMillis }
}
```

- [ ] **Step 2: Write the failing test.** Create `MemoryIndexerTest.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.core.common.FixedAtlasClock
import dev.sathwik.atlas.core.model.MemorySource
import dev.sathwik.atlas.feature.memory.index.MemoryIndexer
import dev.sathwik.atlas.feature.memory.retention.RetentionPolicy
import dev.sathwik.atlas.feature.memory.store.MemoryStore
import kotlinx.coroutines.test.runTest
import org.junit.Test
import java.time.Duration

class MemoryIndexerTest {
    private fun rec(id: String, content: String) =
        RawRecord(MemorySource.SMS, id, "s", content, timestampMillis = 0L)

    @Test fun `indexes records with embeddings and expiry`() = runTest {
        val dao = FakeMemoryDao()
        val indexer = MemoryIndexer(
            readers = listOf(FakeSourceReader(MemorySource.SMS, listOf(rec("1", "order dosa"), rec("2", "pay rent")))),
            embedder = FakeEmbedder(),
            store = MemoryStore(dao),
            policy = RetentionPolicy(mapOf(MemorySource.SMS to Duration.ofDays(1)), null),
            clock = FixedAtlasClock(1_000L),
        )
        val n = indexer.indexAll()
        assertThat(n).isEqualTo(2)
        val stored = dao.rows.values.first { it.externalId == "1" }
        assertThat(stored.embedding).isNotNull()
        assertThat(stored.indexedAt).isEqualTo(1_000L)
        assertThat(stored.retentionExpiresAt).isEqualTo(1_000L + Duration.ofDays(1).toMillis())
    }

    @Test fun `stores entries even when the embedder is unavailable`() = runTest {
        val dao = FakeMemoryDao()
        val indexer = MemoryIndexer(
            readers = listOf(FakeSourceReader(MemorySource.SMS, listOf(rec("1", "hello")))),
            embedder = FakeEmbedder(available = false),
            store = MemoryStore(dao),
            policy = RetentionPolicy.DEFAULT,
            clock = FixedAtlasClock(0L),
        )
        assertThat(indexer.indexAll()).isEqualTo(1)
        assertThat(dao.rows.values.first().embedding).isNull()
    }

    @Test fun `re-indexing the same record is idempotent`() = runTest {
        val dao = FakeMemoryDao()
        val reader = FakeSourceReader(MemorySource.SMS, listOf(rec("1", "hello")))
        val indexer = MemoryIndexer(
            listOf(reader), FakeEmbedder(), MemoryStore(dao), RetentionPolicy.DEFAULT, FixedAtlasClock(0L),
        )
        indexer.indexAll()
        indexer.indexAll()
        assertThat(dao.count()).isEqualTo(1)
    }
}
```

- [ ] **Step 3: Run to verify it fails.**
Run: `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat :feature:memory:testDebugUnitTest --tests "*MemoryIndexerTest*" --console=plain`
Expected: FAIL (unresolved `MemoryIndexer`).

- [ ] **Step 4: Implement.** Create `index/MemoryIndexer.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory.index

import dev.sathwik.atlas.core.common.AtlasClock
import dev.sathwik.atlas.feature.memory.Embedder
import dev.sathwik.atlas.feature.memory.MemorySourceReader
import dev.sathwik.atlas.feature.memory.embed.Quantizer
import dev.sathwik.atlas.feature.memory.retention.RetentionPolicy
import dev.sathwik.atlas.feature.memory.store.MemoryStore

/** Reads each source, embeds the text (when the model is available), and stores it with expiry. */
class MemoryIndexer(
    private val readers: List<MemorySourceReader>,
    private val embedder: Embedder,
    private val store: MemoryStore,
    private val policy: RetentionPolicy,
    private val clock: AtlasClock,
) {
    suspend fun indexAll(): Int = readers.sumOf { index(it) }

    suspend fun index(reader: MemorySourceReader): Int {
        val now = clock.nowEpochMillis()
        var stored = 0
        for (record in reader.read()) {
            val embedding = embedder.embed("${record.subject} ${record.content}")
                ?.let { Quantizer.quantize(it) }
            store.upsert(
                record = record,
                embedding = embedding,
                indexedAt = now,
                expiresAt = policy.expiryFor(record.source, now),
            )
            stored++
        }
        return stored
    }
}
```

- [ ] **Step 5: Run to verify it passes.**
Run: `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat :feature:memory:testDebugUnitTest --tests "*MemoryIndexerTest*" --console=plain`
Expected: PASS (3 tests). Confirm in the XML.

- [ ] **Step 6: Commit.**
```bash
git add feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/index/MemoryIndexer.kt feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/MemoryIndexerTest.kt feature/memory/src/test/kotlin/dev/sathwik/atlas/feature/memory/Fakes.kt
git commit -m "feat(memory): add MemoryIndexer wiring reader to embedder to store with tests"
```

---

### Task 9: Device impls + Hilt module + app wiring + verify + merge

**Files:**
- Create: `feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/sms/SmsReader.kt`
- Create: `feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/onnx/MiniLmModelProvider.kt`
- Create: `feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/onnx/OnnxMiniLmEmbedder.kt`
- Create: `feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/di/MemoryModule.kt`
- Modify: `app/build.gradle.kts:33` (after `:feature:voice`)

**Interfaces:**
- Consumes: everything above. Produces the wired Hilt graph for `MemoryIndexer` + `MemorySearchEngine` + `MemoryStore`.

- [ ] **Step 1: SMS reader (device).** Create `sms/SmsReader.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory.sms

import android.content.Context
import android.database.Cursor
import android.net.Uri
import dev.sathwik.atlas.core.model.MemorySource
import dev.sathwik.atlas.feature.memory.MemorySourceReader
import dev.sathwik.atlas.feature.memory.RawRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads SMS inbox/sent via ContentResolver. Returns empty when READ_SMS is not granted. */
class SmsReader(private val context: Context) : MemorySourceReader {

    override val source: MemorySource = MemorySource.SMS

    override suspend fun read(sinceMillis: Long): List<RawRecord> = withContext(Dispatchers.IO) {
        val uri = Uri.parse("content://sms")
        val projection = arrayOf("_id", "address", "body", "date", "type")
        val out = ArrayList<RawRecord>()
        val cursor: Cursor = runCatching {
            context.contentResolver.query(
                uri, projection, "date > ?", arrayOf(sinceMillis.toString()), "date DESC",
            )
        }.getOrNull() ?: return@withContext emptyList()
        cursor.use { c ->
            val idCol = c.getColumnIndex("_id")
            val addrCol = c.getColumnIndex("address")
            val bodyCol = c.getColumnIndex("body")
            val dateCol = c.getColumnIndex("date")
            val typeCol = c.getColumnIndex("type")
            while (c.moveToNext()) {
                val body = if (bodyCol >= 0) c.getString(bodyCol).orEmpty() else ""
                if (body.isBlank()) continue
                val address = if (addrCol >= 0) c.getString(addrCol).orEmpty() else ""
                val date = if (dateCol >= 0) c.getLong(dateCol) else 0L
                val type = if (typeCol >= 0) c.getInt(typeCol) else 0
                out.add(
                    RawRecord(
                        source = MemorySource.SMS,
                        externalId = if (idCol >= 0) c.getString(idCol).orEmpty() else body.hashCode().toString(),
                        subject = address,
                        content = body,
                        timestampMillis = date,
                        metadata = mapOf("type" to if (type == 2) "sent" else "inbox"),
                    ),
                )
            }
        }
        out
    }
}
```

- [ ] **Step 2: Model provider (device).** Create `onnx/MiniLmModelProvider.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory.onnx

import android.content.Context
import java.io.File

/** Locates the MiniLM ONNX model + vocab in the app's files dir (provisioned separately, not bundled). */
class MiniLmModelProvider(private val context: Context) {
    val dir: File get() = File(context.filesDir, "minilm")
    val modelFile: File get() = File(dir, "model.onnx")
    val vocabFile: File get() = File(dir, "vocab.txt")

    fun isInstalled(): Boolean = modelFile.exists() && vocabFile.exists()

    /** Reads vocab.txt into a token→id map (line number is the id), or null if absent. */
    fun loadVocab(): Map<String, Int>? {
        if (!vocabFile.exists()) return null
        return runCatching {
            vocabFile.readLines().withIndex().associate { (i, line) -> line.trim() to i }
        }.getOrNull()
    }
}
```

- [ ] **Step 3: ONNX embedder (device).** Create `onnx/OnnxMiniLmEmbedder.kt`:
```kotlin
package dev.sathwik.atlas.feature.memory.onnx

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import dev.sathwik.atlas.feature.memory.Embedder
import dev.sathwik.atlas.feature.memory.embed.EmbeddingMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.LongBuffer

/** On-device embeddings via ONNX Runtime + MiniLM-L6-v2. Returns null when the model is absent. */
class OnnxMiniLmEmbedder(
    private val models: MiniLmModelProvider,
    override val dimension: Int = 384,
) : Embedder {

    private val env: OrtEnvironment by lazy { OrtEnvironment.getEnvironment() }

    override suspend fun isAvailable(): Boolean = models.isInstalled()

    override suspend fun embed(text: String): FloatArray? = withContext(Dispatchers.IO) {
        val vocab = models.loadVocab() ?: return@withContext null
        if (!models.modelFile.exists()) return@withContext null
        val tokenizer = WordPieceTokenizer(vocab)
        val enc = tokenizer.encode(text)
        val seq = enc.ids.size
        var session: OrtSession? = null
        try {
            session = env.createSession(models.modelFile.absolutePath, OrtSession.SessionOptions())
            val ids = OnnxTensor.createTensor(env, LongBuffer.wrap(enc.ids), longArrayOf(1, seq.toLong()))
            val mask = OnnxTensor.createTensor(env, LongBuffer.wrap(enc.mask), longArrayOf(1, seq.toLong()))
            val tokenTypes = OnnxTensor.createTensor(
                env, LongBuffer.wrap(LongArray(seq)), longArrayOf(1, seq.toLong()),
            )
            val inputs = mapOf(
                "input_ids" to ids,
                "attention_mask" to mask,
                "token_type_ids" to tokenTypes,
            )
            session.run(inputs).use { results ->
                @Suppress("UNCHECKED_CAST")
                val last = (results[0].value as Array<Array<FloatArray>>)[0] // [seq][dim]
                val pooled = EmbeddingMath.meanPool(last, IntArray(seq) { enc.mask[it].toInt() })
                EmbeddingMath.l2Normalize(pooled)
            }.also {
                ids.close(); mask.close(); tokenTypes.close()
            }
        } catch (t: Throwable) {
            null
        } finally {
            session?.close()
        }
    }
}
```
> The MiniLM ONNX export commonly takes `input_ids`, `attention_mask`, `token_type_ids` and returns `last_hidden_state` as output 0. If the provisioned model omits `token_type_ids`, drop it from `inputs` during the on-device bring-up. This file is compile-verified here; tensor I/O is validated on the S23.

- [ ] **Step 4: Hilt module.** Create `di/MemoryModule.kt`:
```kotlin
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
```
> `AtlasClock` is already provided by `:core:data`'s `DataModule.provideClock()`; `MemoryDao` by `DataModule.provideMemoryDao()`. No duplicate bindings.

- [ ] **Step 5: Wire app.** In `app/build.gradle.kts`, after `implementation(project(":feature:voice"))` add:
```kotlin
    implementation(project(":feature:memory"))
```

- [ ] **Step 6: Full verify.**
Run: `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat test assembleDebug --console=plain`
Expected: `BUILD SUCCESSFUL`; APK at `app/build/outputs/apk/debug/app-debug.apk`. Confirm `feature/memory/build/test-results/testDebugUnitTest/*.xml` shows all memory tests (EmbeddingMath, Quantizer, WordPieceTokenizer, KeywordScorer, VectorRanker, MemorySearchEngine, RetentionPolicy, MemoryStore, MemoryIndexer) ran and passed, and that the Hilt graph (`:app:hiltJavaCompileDebug`) compiled (proves `MemoryModule` resolves).

- [ ] **Step 7: Commit (granular).**
```bash
git add feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/sms/SmsReader.kt
git commit -m "feat(memory): add SMS ContentResolver source reader"
git add feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/onnx/MiniLmModelProvider.kt feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/onnx/OnnxMiniLmEmbedder.kt
git commit -m "feat(memory): add ONNX MiniLM embedder and model provider"
git add feature/memory/src/main/kotlin/dev/sathwik/atlas/feature/memory/di/MemoryModule.kt
git commit -m "feat(memory): add Hilt MemoryModule"
git add app/build.gradle.kts
git commit -m "build(app): depend on :feature:memory"
```

- [ ] **Step 8: Finish the branch (use superpowers:finishing-a-development-branch).** After verifying green:
```bash
git checkout main
git merge --no-ff phase-5-memory -m "merge: Phase 5 — on-device Memory (SMS reader, ONNX MiniLM embeddings, hybrid search, retention)"
git branch -d phase-5-memory
```

## Done When
- `:feature:memory` exists with SMS reader, ONNX MiniLM embedder (+ pure-Kotlin WordPiece tokenizer), INT8 quantizer, in-Kotlin cosine vector ranker, keyword scorer, hybrid `MemorySearchEngine` (fusion + dedup), `MemoryStore`, `RetentionPolicy`, and `MemoryIndexer`.
- `:core:data` has the FTS4 `memory_fts` keyword index and the new `MemoryDao` queries (DB v2).
- All new logic is JVM-unit-tested (~30 new tests across 9 files); device-only paths (SMS read, ONNX session) are compile-verified.
- Graceful degradation: missing model → keyword-only; missing `READ_SMS` → empty read, no crash.
- `./gradlew test assembleDebug` green; app depends on `:feature:memory`; merged to `main` with `--no-ff`.

## On-device smoke test (S23, for the user)
1. Sideload the APK; grant `READ_SMS` when prompted (or via Settings → Apps → Atlas → Permissions).
2. Provision the MiniLM model: push `model.onnx` + `vocab.txt` into `…/files/minilm/` (e.g. `adb push model.onnx /sdcard/…` then copy, or a debug import action). Without it, search runs keyword-only.
3. Trigger an index (debug entry point / forthcoming P7 UI), then query memory — expect semantically relevant SMS to rank for paraphrased queries and keyword matches for exact terms.
4. Exercise "forget SMS" → confirm `memory_entries` for SMS are cleared.

## Self-Review
- **Spec coverage (design doc P5 row):** source readers (SMS ✅), embedding model (ONNX MiniLM ✅), on-device vector (cosine-over-BLOB ✅) + keyword (FTS4 + in-Kotlin scorer ✅, documented FTS5→FTS4 substitution), retention policies ✅, "forget" (`forget`/`forgetAll` ✅). "Embedding quantization + ranking + dedup JVM-tested" ✅ (Quantizer, VectorRanker/KeywordScorer/MemorySearchEngine, dedup test).
- **Strict-local:** no network anywhere; ONNX runs locally; degrades when model/permission absent. ✅
- **Interface+fake discipline:** `MemorySourceReader`/`Embedder` interfaces with `FakeSourceReader`/`FakeEmbedder`; `MemoryDao` faked via `FakeMemoryDao`; device impls (`SmsReader`, `OnnxMiniLmEmbedder`) compile-verified only. ✅
- **Dependency direction:** `:feature:memory` → `:core:data`/`:core:model`/`:core:common`; no core→feature edge. ✅
- **Risks:** (1) `onnxruntime-android` artifact version — adjust catalog if 1.20.0 doesn't resolve. (2) MiniLM ONNX input/output names — adjust `inputs`/output cast on-device. (3) Room external-content FTS4 rowid join — verified at compile by Room's query validator; behavior confirmed on device. (4) `FakeMemoryDao` mutate-while-iterate — fallback one-liner noted in Task 7.
- **Not in this phase (correctly deferred):** the top-level voice→planner→ladder→ledger orchestrator (planned around P7); additional readers (WhatsApp/Gmail/Notes/Calendar) behind the same interface; `abiFilters` APK slimming. These are tracked in `docs/HANDOVER.md §6`.
```
