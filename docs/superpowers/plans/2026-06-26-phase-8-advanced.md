# Phase 8 — Advanced (Learner / Macro / Marketplace / Tiered Ladder) Implementation Plan

> REQUIRED SUB-SKILL: superpowers:executing-plans. Checkbox steps.

**Goal:** The "gets smarter" layer: a **Learner** that mines the trust ledger for improvement suggestions (3 loops), a **Macro recorder** that turns a captured action sequence into a reusable skill, a **local Marketplace** for installing skill packages on-device, and completion of the **3-tier action ladder** with dormant, feature-detected Tier-1 (AppFunctions) and Tier-3 (Vision) adapters. Strictly on-device.

**Architecture:** All four cores are pure logic and JVM-tested. `SuggestionEngine` analyzes `List<LedgerEntry>` → deterministic `List<LearnerSuggestion>`. `MacroRecorder` is a small state machine → a `Macro(Plan)`. `LocalSkillCatalog` lists/installs skill manifests behind a `SkillManifestSource` port. The `ActionLadder` gains `TierAdapter` collaborators (Tier-1/Tier-3) that default to a `DormantTierAdapter`, preserving today's Tier-2 behavior while making the three tiers real-shaped and unit-testable. Device specifics (real AppFunctions, MediaProjection vision) stay behind the dormant adapters for the S23.

**Tech Stack:** Kotlin, Coroutines, Hilt, kotlinx.serialization, Room (existing `LearnerSuggestionDao`/`SkillDao`), JUnit4 + Truth + coroutines-test.

## Global Constraints
All prior constraints. Strictly on-device. features→core (only `:feature:assistant` may cross to features). Many small atomic commits, no AI signature. Interface+fake; logic JVM-tested. Verify with the standard gradlew line (no `clean`); confirm tests via `build/test-results`.

## File Structure
```
settings.gradle.kts                                   + include(":feature:learner")
core/model/.../Macro.kt                               (new domain types: Macro)
feature/learner/build.gradle.kts
feature/learner/src/main/kotlin/.../feature/learner/
  LearnerConfig.kt
  SuggestionEngine.kt                                 [JVM-tested]
  MacroRecorder.kt                                    [JVM-tested]
  LearnerRepository.kt
  market/SkillManifestSource.kt  market/LocalSkillCatalog.kt   [JVM-tested]
  di/LearnerModule.kt
feature/learner/src/test/...                          (Fakes + 3 test files)

feature/actions/.../ladder/TierAdapter.kt             (new) + ActionLadder.kt (modified)  [JVM-tested]
feature/actions/.../ladder/AppFunctionsAdapter.kt  ladder/VisionAdapter.kt
feature/actions/src/test/.../TieredLadderTest.kt
app/build.gradle.kts                                  + :feature:learner
```

---

### Task 1: `:feature:learner` module + SuggestionEngine (3 loops, TDD)

- [ ] **settings:** `include(":feature:learner")`. **`feature/learner/build.gradle.kts`:** `atlas.android.library` + `atlas.hilt` + `kotlin.serialization`; deps `:core:model`, `:core:common`, `:core:data`, `kotlinx.serialization.json`, `kotlinx.coroutines.android`; test `kotlinx.coroutines.test`.
- [ ] **`LearnerConfig.kt`:** `data class LearnerConfig(val failureThreshold: Int = 2, val promotionThreshold: Int = 3, val patternThreshold: Int = 3)`.
- [ ] **Test first** (`SuggestionEngineTest`): build `LedgerEntry` lists and assert —
  - ≥2 entries whose step for `whatsapp.send_message` failed → one `SELECTOR_UPDATE` (evidence ids present);
  - ≥3 entries succeeding for `whatsapp.send_message` with no failures → one `TRUST_PROMOTION`;
  - ≥3 entries with the same normalized `intent` → one `INTENT_PATTERN`;
  - below thresholds → empty.
- [ ] **`SuggestionEngine.kt`:**
```kotlin
package dev.sathwik.atlas.feature.learner

import dev.sathwik.atlas.core.model.LedgerEntry
import dev.sathwik.atlas.core.model.LearnerSuggestion
import dev.sathwik.atlas.core.model.Outcome
import dev.sathwik.atlas.core.model.SuggestionType

/** Mines the trust ledger for improvement suggestions. Pure + deterministic (stable ids/order). */
class SuggestionEngine(private val config: LearnerConfig = LearnerConfig()) {

    fun analyze(history: List<LedgerEntry>): List<LearnerSuggestion> {
        val out = mutableListOf<LearnerSuggestion>()
        out += selectorAndTrust(history)
        out += intentPatterns(history)
        return out.sortedBy { it.id }
    }

    private fun selectorAndTrust(history: List<LedgerEntry>): List<LearnerSuggestion> {
        data class Agg(val ok: MutableList<String> = mutableListOf(), val bad: MutableList<String> = mutableListOf())
        val byAction = linkedMapOf<String, Agg>()
        for (entry in history) {
            for (step in entry.steps) {
                val key = "${step.skill}.${step.action}"
                val agg = byAction.getOrPut(key) { Agg() }
                if (step.result.startsWith("FAILED") || entry.outcome == Outcome.FAILED) agg.bad += entry.id
                else if (step.result.startsWith("SUCCESS") || entry.outcome == Outcome.COMPLETED) agg.ok += entry.id
            }
        }
        val result = mutableListOf<LearnerSuggestion>()
        byAction.forEach { (key, agg) ->
            if (agg.bad.size >= config.failureThreshold) {
                result += LearnerSuggestion(
                    id = "selector_update:$key",
                    suggestionType = SuggestionType.SELECTOR_UPDATE,
                    rationale = "$key failed ${agg.bad.size} times — its selectors may be stale.",
                    evidenceInteractionIds = agg.bad.toList(),
                    proposedChangeJson = """{"skillAction":"$key"}""",
                    status = "pending",
                )
            }
            if (agg.bad.isEmpty() && agg.ok.size >= config.promotionThreshold) {
                result += LearnerSuggestion(
                    id = "trust_promotion:$key",
                    suggestionType = SuggestionType.TRUST_PROMOTION,
                    rationale = "$key succeeded ${agg.ok.size} times — consider raising its trust level.",
                    evidenceInteractionIds = agg.ok.toList(),
                    proposedChangeJson = """{"skillAction":"$key"}""",
                    status = "pending",
                )
            }
        }
        return result
    }

    private fun intentPatterns(history: List<LedgerEntry>): List<LearnerSuggestion> {
        val byIntent = history.groupBy { it.intent.trim().lowercase() }
        return byIntent.filter { it.key.isNotEmpty() && it.value.size >= config.patternThreshold }
            .map { (intent, entries) ->
                LearnerSuggestion(
                    id = "intent_pattern:$intent",
                    suggestionType = SuggestionType.INTENT_PATTERN,
                    rationale = "You asked \"$intent\" ${entries.size} times — Atlas can offer it as a shortcut.",
                    evidenceInteractionIds = entries.map { it.id },
                    proposedChangeJson = """{"intent":"$intent"}""",
                    status = "pending",
                )
            }
    }
}
```
- [ ] **Run → PASS. Commit:** `build: add :feature:learner module` ; `feat(learner): add SuggestionEngine (3 loops) with tests`.

---

### Task 2: MacroRecorder (TDD) + LearnerRepository + Hilt

- [ ] **`core/model/.../Macro.kt`:** `data class Macro(val name: String, val plan: Plan)`.
- [ ] **Test first** (`MacroRecorderTest`): start→record 2 steps→stop("reorder")→Macro with `plan.steps.size==2`, `plan.intent=="reorder"`; stop with nothing recorded → null; record while not recording → ignored; cancel clears.
- [ ] **`MacroRecorder.kt`:**
```kotlin
package dev.sathwik.atlas.feature.learner

import dev.sathwik.atlas.core.model.ActionStep
import dev.sathwik.atlas.core.model.Macro
import dev.sathwik.atlas.core.model.Plan

/** Captures a sequence of action steps and compiles them into a replayable Macro (a Plan). */
class MacroRecorder {
    private val steps = mutableListOf<ActionStep>()
    var isRecording: Boolean = false
        private set

    fun start() { steps.clear(); isRecording = true }
    fun record(step: ActionStep) { if (isRecording) steps.add(step) }
    fun cancel() { isRecording = false; steps.clear() }

    /** Stops recording; returns the Macro, or null if nothing was captured. */
    fun stop(name: String): Macro? {
        if (!isRecording || steps.isEmpty()) { isRecording = false; steps.clear(); return null }
        val macro = Macro(name, Plan(intent = name, steps = steps.toList()))
        isRecording = false
        steps.clear()
        return macro
    }
}
```
- [ ] **`LearnerRepository.kt`** (`@Inject` `LearnerSuggestionDao`): `suspend fun save(suggestions: List<LearnerSuggestion>)` (maps domain→entity, joins evidence ids with `,`), `fun pending(): Flow<List<LearnerSuggestion>>` (maps entity→domain). **`di/LearnerModule.kt`:** `@Provides` `SuggestionEngine`, `MacroRecorder`.
- [ ] **Run → PASS. Commit:** `feat(model): add Macro type` ; `feat(learner): add MacroRecorder with tests` ; `feat(learner): add LearnerRepository and Hilt module`.

---

### Task 3: Local Marketplace (TDD)

- [ ] **`market/SkillManifestSource.kt`:** `interface SkillManifestSource { suspend fun available(): List<SkillRecord> }` (on-device source — bundled assets / filesDir; no cloud).
- [ ] **Test first** (`LocalSkillCatalogTest`, with a fake source + fake `SkillDao`): `available()` returns the source list minus already-installed; `install(record)` upserts to the dao and marks it installed.
- [ ] **`market/LocalSkillCatalog.kt`:**
```kotlin
package dev.sathwik.atlas.feature.learner.market

import dev.sathwik.atlas.core.data.dao.SkillDao
import dev.sathwik.atlas.core.data.entity.SkillEntity
import dev.sathwik.atlas.core.model.SkillRecord

/** On-device skill marketplace: lists installable manifests and installs them into the skills table. */
class LocalSkillCatalog(
    private val source: SkillManifestSource,
    private val dao: SkillDao,
) {
    suspend fun available(): List<SkillRecord> {
        val installed = installedPackages()
        return source.available().filter { it.packageName !in installed }
    }

    suspend fun install(record: SkillRecord) {
        dao.upsert(
            SkillEntity(
                id = record.id, packageName = record.packageName, displayName = record.displayName,
                version = record.version, source = record.source.name, trustLevel = record.trustLevel.name,
                enabled = record.enabled, healthScore = record.healthScore, manifestJson = record.manifestJson,
            ),
        )
    }

    private suspend fun installedPackages(): Set<String> =
        runCatching { dao.allOnce().map { it.packageName }.toSet() }.getOrDefault(emptySet())
}
```
- [ ] **`SkillDao` addition** (`:core:data`): `@Query("SELECT * FROM skills") suspend fun allOnce(): List<SkillEntity>` (the existing `stream()` is a Flow; the catalog needs a one-shot read). Add the override to the test fake.
- [ ] **Run → PASS. Commit:** `feat(data): add one-shot skills query` ; `feat(learner): add on-device skill marketplace with tests`.

---

### Task 4: Tier-1/Tier-3 adapters + 3-tier ActionLadder (TDD)

- [ ] **`feature/actions/.../ladder/TierAdapter.kt`:**
```kotlin
package dev.sathwik.atlas.feature.actions.ladder

import dev.sathwik.atlas.core.model.ActionResult
import dev.sathwik.atlas.core.model.ActionStep
import dev.sathwik.atlas.core.model.Tier

/** A ladder tier that may handle a step. Returns null to defer to the next tier. */
interface TierAdapter {
    val tier: Tier
    suspend fun isAvailable(): Boolean
    suspend fun execute(step: ActionStep): ActionResult?
}

/** A tier that is present in the design but not active on this device. */
class DormantTierAdapter(override val tier: Tier) : TierAdapter {
    override suspend fun isAvailable(): Boolean = false
    override suspend fun execute(step: ActionStep): ActionResult? = null
}
```
- [ ] **`AppFunctionsAdapter.kt`** = `DormantTierAdapter(Tier.APPFUNCTIONS)` subclass placeholder; **`VisionAdapter.kt`** = `DormantTierAdapter(Tier.VISION)` placeholder (real impls land on the S23). Keep as thin classes so DI can swap them.
- [ ] **Modify `ActionLadder`** to add `tier1` + `tier3` params (defaulting to dormant) and the selection logic: try Tier-1 if available; else run Tier-2 driver; if Tier-2 fails and Tier-3 is available, try Tier-3.
- [ ] **Test first** (`TieredLadderTest`, fakes implementing `TierAdapter` + reuse a fake driver/controller): Tier-1 available → its result wins (driver untouched); Tier-1 dormant → driver result; driver `Failure` + Tier-3 available → Tier-3 result.
- [ ] **Run → PASS** (and existing `ActionLadder`/orchestrator tests still green — defaults preserve behavior). **Commit:** `feat(actions): add TierAdapter and dormant Tier-1/Tier-3 adapters` ; `feat(actions): make ActionLadder consult all three tiers with tests`.

---

### Task 5: DI + wire app + verify + merge

- [ ] **`ActionsModule`**: provide `ActionLadder` with explicit `AppFunctionsAdapter()`/`VisionAdapter()` (dormant) so the tiered shape is live.
- [ ] **app:** depend on `:feature:learner`.
- [ ] **Full verify:** `test assembleDebug` green; APK present.
- [ ] **Commit + merge `--no-ff`.**

## Done When
- `SuggestionEngine` (3 loops), `MacroRecorder`, `LocalSkillCatalog`, and the 3-tier `ActionLadder` all exist and are JVM-tested (~12 new tests).
- Dormant Tier-1/Tier-3 keep current behavior; existing tests stay green.
- `./gradlew test assembleDebug` green; merged `--no-ff`.

## Self-Review
- **Spec (design doc P8):** Learner (3 loops) ✅, Macro recorder ✅, Marketplace (on-device) ✅, Tier-1 AppFunctions adapter ✅ (dormant), Tier-3 Vision adapter ✅ (dormant). "Logic JVM-tested; device paths on S23" ✅.
- **Strict-local:** marketplace source is on-device (assets/files); no cloud. AppFunctions/Vision feature-detected, dormant by default.
- **Risks:** `LedgerEntry`/`LearnerSuggestion` field shapes (verified against `:core:model`); `ActionLadder` signature change is additive (defaults) so callers compile. Real AppFunctions (Android 16) + Vision (MediaProjection) on S23.
- **Deferred:** wiring the learner UI into Settings, surfacing macros as runnable skills in the orchestrator, and live AppFunctions/Vision — follow-ups; the engines are ready.
```
