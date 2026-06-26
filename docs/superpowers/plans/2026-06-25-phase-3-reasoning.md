# Phase 3 — Reasoning Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Turn transcribed text into a validated, executable `Plan`, fully on-device. A pluggable `LlmEngine` (real **Gemini Nano via AICore** primary, `FakeLlmEngine` for tests) generates a JSON plan; a `PlanParser` validates it against the available skills; a deterministic `HeuristicPlanner` is the guaranteed-working fallback when no neural model is present. The `Planner` orchestrates engine→parse→validate, falls back to heuristics, and asks a clarifying question when intent is ambiguous.

**Architecture:** `:feature:reasoning` depends only on `:core:model` + `:core:common` (no dependency on `:feature:actions` — the skill vocabulary is passed in as `List<SkillInfo>`). `LlmEngine` raw text-gen sits behind an interface; `AiCoreLlmEngine` wraps the AICore `GenerativeModel`; everything that *uses* the engine is unit-tested with `FakeLlmEngine`. Strictly on-device, zero cloud.

**Tech Stack:** AICore SDK `com.google.ai.edge.aicore:aicore:0.0.1-exp02`, kotlinx-serialization (JSON plan), Coroutines, Hilt, JUnit4 + Truth + coroutines-test.

## Global Constraints

- All prior-phase constraints apply (native Kotlin, **zero cloud**, minSdk 34/targetSdk 35/compileSdk 35, JVM 21, `dev.sathwik.atlas.*`, src/main/kotlin, no AI signature, granular commits).
- On-device LLM = **AICore/Gemini Nano primary, deterministic heuristic fallback**. No bundled model in this phase; no network.
- The planner must never invent a skill/action not in the supplied catalog — `PlanParser` drops/rejects unknown steps.

---

## File Structure

```
gradle/libs.versions.toml                         + aicore
feature/reasoning/build.gradle.kts                (atlas.android.library + atlas.hilt + serialization + aicore)
feature/reasoning/src/main/AndroidManifest.xml
feature/reasoning/src/main/kotlin/dev/sathwik/atlas/feature/reasoning/
  catalog/SkillInfo.kt            SkillInfo, ActionInfo (skill vocabulary passed to the planner)
  llm/LlmEngine.kt                LlmEngine interface + LlmResult
  llm/AiCoreLlmEngine.kt          real Gemini Nano via AICore (device-only)
  plan/PlanDtos.kt                @Serializable PlanDto/StepDto (LLM JSON shape)
  plan/PlanParser.kt              JSON -> Plan, validated vs catalog              [JVM-tested]
  plan/HeuristicPlanner.kt        rule-based text -> Plan fallback                 [JVM-tested]
  prompt/PromptBuilder.kt         system prompt from catalog + memory + context    [JVM-tested]
  Planner.kt                      orchestrator: engine -> parse -> fallback/clarify [JVM-tested]
  di/ReasoningModule.kt           Hilt bindings
feature/reasoning/src/test/kotlin/dev/sathwik/atlas/feature/reasoning/
  FakeLlmEngine.kt
  PlanParserTest.kt
  HeuristicPlannerTest.kt
  PromptBuilderTest.kt
  PlannerTest.kt
```

`:feature:reasoning` added to settings; `:app` depends on it.

---

### Task 1: Catalog + AICore dep + module skeleton

- [ ] **Step 1: Catalog** — `[versions]` add `aicore = "0.0.1-exp02"`; `[libraries]` add `aicore = { group = "com.google.ai.edge.aicore", name = "aicore", version.ref = "aicore" }`.
- [ ] **Step 2: settings** — `include(":feature:reasoning")`.
- [ ] **Step 3: `feature/reasoning/build.gradle.kts`:**

```kotlin
plugins {
    alias(libs.plugins.atlas.android.library)
    alias(libs.plugins.atlas.hilt)
    alias(libs.plugins.kotlin.serialization)
}
android {
    namespace = "dev.sathwik.atlas.feature.reasoning"
}
dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.aicore)
    testImplementation(libs.kotlinx.coroutines.test)
}
```

- [ ] **Step 4:** `feature/reasoning/src/main/AndroidManifest.xml` = `<manifest />`. Commit:

```bash
git add gradle/libs.versions.toml settings.gradle.kts feature/reasoning/build.gradle.kts feature/reasoning/src/main/AndroidManifest.xml
git commit -m "build: add AICore dependency and :feature:reasoning module skeleton"
```

---

### Task 2: SkillInfo catalog + LlmEngine interface

- [ ] **Step 1: `catalog/SkillInfo.kt`:**

```kotlin
package dev.sathwik.atlas.feature.reasoning.catalog

/** One action a skill supports, with its parameter names. */
data class ActionInfo(val name: String, val params: List<String>)

/** A skill (app) the planner may target, with its supported actions. */
data class SkillInfo(val skill: String, val displayName: String, val actions: List<ActionInfo>)
```

- [ ] **Step 2: `llm/LlmEngine.kt`:**

```kotlin
package dev.sathwik.atlas.feature.reasoning.llm

/** Raw on-device text generation. Implemented by AICore (device) and a fake (tests). */
interface LlmEngine {
    val name: String
    suspend fun isAvailable(): Boolean
    suspend fun generate(prompt: String): LlmResult
}

sealed interface LlmResult {
    data class Text(val text: String) : LlmResult
    data class Unavailable(val reason: String) : LlmResult
}
```

- [ ] **Step 3: Commit:**

```bash
git add feature/reasoning/src/main/kotlin/dev/sathwik/atlas/feature/reasoning/catalog feature/reasoning/src/main/kotlin/dev/sathwik/atlas/feature/reasoning/llm/LlmEngine.kt
git commit -m "feat(reasoning): add SkillInfo catalog and LlmEngine abstraction"
```

---

### Task 3: Plan JSON DTOs + PlanParser (TDD)

**Interfaces:** Produces `PlanParser.parse(json, catalog): PlanParseResult` (`Parsed(Plan)` | `Invalid(reason)`), dropping steps whose skill/action aren't in the catalog; `Invalid` when no valid steps remain or JSON is malformed.

- [ ] **Step 1: `plan/PlanDtos.kt`:**

```kotlin
package dev.sathwik.atlas.feature.reasoning.plan

import kotlinx.serialization.Serializable

@Serializable
data class StepDto(val skill: String, val action: String, val params: Map<String, String> = emptyMap())

@Serializable
data class PlanDto(val intent: String = "", val steps: List<StepDto> = emptyList())
```

- [ ] **Step 2: Write failing `PlanParserTest.kt`:**

```kotlin
package dev.sathwik.atlas.feature.reasoning

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.feature.reasoning.catalog.ActionInfo
import dev.sathwik.atlas.feature.reasoning.catalog.SkillInfo
import dev.sathwik.atlas.feature.reasoning.plan.PlanParseResult
import dev.sathwik.atlas.feature.reasoning.plan.PlanParser
import org.junit.Test

class PlanParserTest {
    private val catalog = listOf(
        SkillInfo("whatsapp", "WhatsApp", listOf(ActionInfo("send_message", listOf("to", "text")))),
    )

    @Test fun `parses a valid single-step plan`() {
        val json = """{"intent":"msg mom","steps":[{"skill":"whatsapp","action":"send_message","params":{"to":"Mom","text":"hi"}}]}"""
        val result = PlanParser.parse(json, catalog)
        assertThat(result).isInstanceOf(PlanParseResult.Parsed::class.java)
        val plan = (result as PlanParseResult.Parsed).plan
        assertThat(plan.steps).hasSize(1)
        assertThat(plan.steps[0].params["to"]).isEqualTo("Mom")
    }

    @Test fun `drops steps with unknown skill`() {
        val json = """{"intent":"x","steps":[{"skill":"tinder","action":"swipe","params":{}}]}"""
        assertThat(PlanParser.parse(json, catalog)).isInstanceOf(PlanParseResult.Invalid::class.java)
    }

    @Test fun `tolerates markdown code fences around json`() {
        val json = "```json\n{\"intent\":\"x\",\"steps\":[{\"skill\":\"whatsapp\",\"action\":\"send_message\",\"params\":{}}]}\n```"
        assertThat(PlanParser.parse(json, catalog)).isInstanceOf(PlanParseResult.Parsed::class.java)
    }

    @Test fun `returns Invalid on malformed json`() {
        assertThat(PlanParser.parse("not json", catalog)).isInstanceOf(PlanParseResult.Invalid::class.java)
    }
}
```

- [ ] **Step 3: Run fail; implement `plan/PlanParser.kt`:**

```kotlin
package dev.sathwik.atlas.feature.reasoning.plan

import dev.sathwik.atlas.core.common.AtlasJson
import dev.sathwik.atlas.core.model.ActionStep
import dev.sathwik.atlas.core.model.Plan
import dev.sathwik.atlas.feature.reasoning.catalog.SkillInfo

sealed interface PlanParseResult {
    data class Parsed(val plan: Plan) : PlanParseResult
    data class Invalid(val reason: String) : PlanParseResult
}

object PlanParser {
    fun parse(raw: String, catalog: List<SkillInfo>): PlanParseResult {
        val json = stripFences(raw)
        val dto = runCatching { AtlasJson.decodeFromString(PlanDto.serializer(), json) }
            .getOrElse { return PlanParseResult.Invalid("malformed json: ${it.message}") }
        val actionsBySkill = catalog.associate { s -> s.skill.lowercase() to s.actions.map { it.name }.toSet() }
        val valid = dto.steps.filter { step ->
            actionsBySkill[step.skill.lowercase()]?.contains(step.action) == true
        }.map { ActionStep(it.skill.lowercase(), it.action, it.params) }
        if (valid.isEmpty()) return PlanParseResult.Invalid("no recognised steps")
        return PlanParseResult.Parsed(Plan(intent = dto.intent, steps = valid))
    }

    private fun stripFences(raw: String): String {
        val trimmed = raw.trim()
        if (!trimmed.startsWith("```")) return trimmed
        return trimmed.removePrefix("```json").removePrefix("```").removeSuffix("```").trim()
    }
}
```

- [ ] **Step 4: Run PASS, commit:**

```bash
git add feature/reasoning/src/main/kotlin/dev/sathwik/atlas/feature/reasoning/plan/PlanDtos.kt feature/reasoning/src/main/kotlin/dev/sathwik/atlas/feature/reasoning/plan/PlanParser.kt feature/reasoning/src/test
git commit -m "feat(reasoning): add plan JSON parser with catalog validation and tests"
```

---

### Task 4: HeuristicPlanner + PromptBuilder (TDD)

- [ ] **Step 1: Write failing `HeuristicPlannerTest.kt`:**

```kotlin
package dev.sathwik.atlas.feature.reasoning

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.feature.reasoning.catalog.ActionInfo
import dev.sathwik.atlas.feature.reasoning.catalog.SkillInfo
import dev.sathwik.atlas.feature.reasoning.plan.HeuristicPlanner
import org.junit.Test

class HeuristicPlannerTest {
    private val catalog = listOf(
        SkillInfo("whatsapp", "WhatsApp", listOf(ActionInfo("send_message", listOf("to", "text")))),
    )

    @Test fun `maps a whatsapp message intent`() {
        val plan = HeuristicPlanner.plan("message Mom on whatsapp that I am running late", catalog)
        assertThat(plan).isNotNull()
        assertThat(plan!!.steps.single().skill).isEqualTo("whatsapp")
        assertThat(plan.steps.single().action).isEqualTo("send_message")
    }

    @Test fun `returns null when no skill keyword present`() {
        assertThat(HeuristicPlanner.plan("what is the meaning of life", catalog)).isNull()
    }
}
```

- [ ] **Step 2: Run fail; implement `plan/HeuristicPlanner.kt`:**

```kotlin
package dev.sathwik.atlas.feature.reasoning.plan

import dev.sathwik.atlas.core.model.ActionStep
import dev.sathwik.atlas.core.model.Plan
import dev.sathwik.atlas.feature.reasoning.catalog.SkillInfo

/**
 * Deterministic, strictly-local fallback planner. Matches the user's text against skill display
 * names / keywords and the first action of the matched skill. Intentionally conservative: returns
 * null rather than guess, so the Planner can ask a clarifying question.
 */
object HeuristicPlanner {
    fun plan(text: String, catalog: List<SkillInfo>): Plan? {
        val lower = text.lowercase()
        val skill = catalog.firstOrNull { s ->
            lower.contains(s.skill.lowercase()) || lower.contains(s.displayName.lowercase())
        } ?: return null
        val action = skill.actions.firstOrNull() ?: return null
        val params = extractParams(lower, text, action.params)
        return Plan(intent = text, steps = listOf(ActionStep(skill.skill, action.name, params)))
    }

    private fun extractParams(lower: String, original: String, names: List<String>): Map<String, String> {
        val out = mutableMapOf<String, String>()
        // Best-effort "to X that Y" extraction for messaging-style actions.
        if ("to" in names) {
            Regex("(?:message|tell|text)\\s+(\\w+)").find(lower)?.groupValues?.getOrNull(1)
                ?.let { out["to"] = it.replaceFirstChar(Char::uppercase) }
        }
        if ("text" in names) {
            Regex("that\\s+(.+)$").find(original)?.groupValues?.getOrNull(1)?.let { out["text"] = it.trim() }
        }
        return out
    }
}
```

- [ ] **Step 3: Write failing `PromptBuilderTest.kt`** then implement `prompt/PromptBuilder.kt`:

`PromptBuilderTest.kt`:
```kotlin
package dev.sathwik.atlas.feature.reasoning

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.feature.reasoning.catalog.ActionInfo
import dev.sathwik.atlas.feature.reasoning.catalog.SkillInfo
import dev.sathwik.atlas.feature.reasoning.prompt.PromptBuilder
import org.junit.Test

class PromptBuilderTest {
    @Test fun `prompt lists skills and the user request`() {
        val catalog = listOf(SkillInfo("whatsapp", "WhatsApp", listOf(ActionInfo("send_message", listOf("to", "text")))))
        val prompt = PromptBuilder.build("send mom hi", catalog, memorySnippets = listOf("Mom = +91..."))
        assertThat(prompt).contains("whatsapp")
        assertThat(prompt).contains("send_message")
        assertThat(prompt).contains("send mom hi")
        assertThat(prompt).contains("JSON")
    }
}
```
`prompt/PromptBuilder.kt`:
```kotlin
package dev.sathwik.atlas.feature.reasoning.prompt

import dev.sathwik.atlas.feature.reasoning.catalog.SkillInfo

/** Builds the system prompt instructing the on-device model to emit a strict JSON plan. */
object PromptBuilder {
    fun build(userRequest: String, catalog: List<SkillInfo>, memorySnippets: List<String>): String {
        val skills = catalog.joinToString("\n") { s ->
            val actions = s.actions.joinToString(", ") { a -> "${a.name}(${a.params.joinToString(",")})" }
            "- ${s.skill}: $actions"
        }
        val memory = if (memorySnippets.isEmpty()) "(none)" else memorySnippets.joinToString("\n") { "- $it" }
        return """
            You are Atlas, an on-device phone assistant. Convert the user request into a JSON plan.
            Only use these skills and actions:
            $skills

            Relevant memory:
            $memory

            Respond with ONLY JSON of shape:
            {"intent":"...","steps":[{"skill":"<skill>","action":"<action>","params":{"k":"v"}}]}

            User request: "$userRequest"
        """.trimIndent()
    }
}
```

- [ ] **Step 4: Run PASS, commit:**

```bash
git add feature/reasoning/src/main/kotlin/dev/sathwik/atlas/feature/reasoning/plan/HeuristicPlanner.kt feature/reasoning/src/main/kotlin/dev/sathwik/atlas/feature/reasoning/prompt feature/reasoning/src/test
git commit -m "feat(reasoning): add heuristic planner and prompt builder with tests"
```

---

### Task 5: Planner orchestrator (TDD with FakeLlmEngine)

**Interfaces:** Produces `Planner(engine).plan(userRequest, catalog, memorySnippets): PlanOutcome` — `Planned(Plan)` | `NeedsClarification(question)`. Strategy: if engine available, generate→parse; on parse-invalid or unavailable, fall back to heuristic; if heuristic also null, `NeedsClarification`.

- [ ] **Step 1: Write `FakeLlmEngine.kt`:**

```kotlin
package dev.sathwik.atlas.feature.reasoning

import dev.sathwik.atlas.feature.reasoning.llm.LlmEngine
import dev.sathwik.atlas.feature.reasoning.llm.LlmResult

class FakeLlmEngine(
    private val available: Boolean = true,
    private val response: LlmResult = LlmResult.Text("{}"),
) : LlmEngine {
    override val name = "fake"
    override suspend fun isAvailable(): Boolean = available
    override suspend fun generate(prompt: String): LlmResult = response
}
```

- [ ] **Step 2: Write failing `PlannerTest.kt`:**

```kotlin
package dev.sathwik.atlas.feature.reasoning

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.feature.reasoning.catalog.ActionInfo
import dev.sathwik.atlas.feature.reasoning.catalog.SkillInfo
import dev.sathwik.atlas.feature.reasoning.llm.LlmResult
import kotlinx.coroutines.test.runTest
import org.junit.Test

class PlannerTest {
    private val catalog = listOf(
        SkillInfo("whatsapp", "WhatsApp", listOf(ActionInfo("send_message", listOf("to", "text")))),
    )

    @Test fun `uses the llm plan when valid`() = runTest {
        val json = """{"intent":"msg","steps":[{"skill":"whatsapp","action":"send_message","params":{"to":"Mom","text":"hi"}}]}"""
        val planner = Planner(FakeLlmEngine(available = true, response = LlmResult.Text(json)))
        val outcome = planner.plan("message mom hi", catalog, emptyList())
        assertThat(outcome).isInstanceOf(PlanOutcome.Planned::class.java)
    }

    @Test fun `falls back to heuristic when engine unavailable`() = runTest {
        val planner = Planner(FakeLlmEngine(available = false))
        val outcome = planner.plan("message Mom on whatsapp that I am late", catalog, emptyList())
        assertThat(outcome).isInstanceOf(PlanOutcome.Planned::class.java)
    }

    @Test fun `asks for clarification when nothing matches`() = runTest {
        val planner = Planner(FakeLlmEngine(available = false))
        val outcome = planner.plan("what is the weather", catalog, emptyList())
        assertThat(outcome).isInstanceOf(PlanOutcome.NeedsClarification::class.java)
    }
}
```

- [ ] **Step 3: Run fail; implement `Planner.kt`:**

```kotlin
package dev.sathwik.atlas.feature.reasoning

import dev.sathwik.atlas.core.model.Plan
import dev.sathwik.atlas.feature.reasoning.catalog.SkillInfo
import dev.sathwik.atlas.feature.reasoning.llm.LlmEngine
import dev.sathwik.atlas.feature.reasoning.llm.LlmResult
import dev.sathwik.atlas.feature.reasoning.plan.HeuristicPlanner
import dev.sathwik.atlas.feature.reasoning.plan.PlanParseResult
import dev.sathwik.atlas.feature.reasoning.plan.PlanParser
import dev.sathwik.atlas.feature.reasoning.prompt.PromptBuilder
import javax.inject.Inject

sealed interface PlanOutcome {
    data class Planned(val plan: Plan, val source: String) : PlanOutcome
    data class NeedsClarification(val question: String) : PlanOutcome
}

/** Orchestrates on-device planning: neural model first, deterministic heuristic fallback, then ask. */
class Planner @Inject constructor(private val engine: LlmEngine) {

    suspend fun plan(
        userRequest: String,
        catalog: List<SkillInfo>,
        memorySnippets: List<String>,
    ): PlanOutcome {
        if (engine.isAvailable()) {
            val prompt = PromptBuilder.build(userRequest, catalog, memorySnippets)
            when (val result = engine.generate(prompt)) {
                is LlmResult.Text ->
                    when (val parsed = PlanParser.parse(result.text, catalog)) {
                        is PlanParseResult.Parsed -> return PlanOutcome.Planned(parsed.plan, engine.name)
                        is PlanParseResult.Invalid -> Unit // fall through to heuristic
                    }
                is LlmResult.Unavailable -> Unit
            }
        }
        HeuristicPlanner.plan(userRequest, catalog)?.let {
            return PlanOutcome.Planned(it, "heuristic")
        }
        return PlanOutcome.NeedsClarification(
            "I'm not sure which app to use for that. Could you say which app and what to do?",
        )
    }
}
```

- [ ] **Step 4: Run PASS, commit:**

```bash
git add feature/reasoning/src/main/kotlin/dev/sathwik/atlas/feature/reasoning/Planner.kt feature/reasoning/src/test/kotlin/dev/sathwik/atlas/feature/reasoning/FakeLlmEngine.kt feature/reasoning/src/test/kotlin/dev/sathwik/atlas/feature/reasoning/PlannerTest.kt
git commit -m "feat(reasoning): add Planner orchestrator with heuristic fallback and clarification"
```

---

### Task 6: AiCoreLlmEngine + Hilt module + wire app + verify + merge

- [ ] **Step 1: `llm/AiCoreLlmEngine.kt`** (real Gemini Nano; device-only, compile-verified):

```kotlin
package dev.sathwik.atlas.feature.reasoning.llm

import android.content.Context
import com.google.ai.edge.aicore.GenerativeModel
import com.google.ai.edge.aicore.generationConfig

/**
 * On-device Gemini Nano via AICore. Reports Unavailable (so the Planner falls back to heuristics)
 * whenever AICore/Nano isn't provisioned on the device or generation fails. Strictly on-device.
 */
class AiCoreLlmEngine(private val context: Context) : LlmEngine {
    override val name = "gemini-nano-aicore"

    private fun newModel(): GenerativeModel = GenerativeModel(
        generationConfig {
            this.context = this@AiCoreLlmEngine.context.applicationContext
            temperature = 0.2f
            topK = 16
            maxOutputTokens = 1024
        },
    )

    override suspend fun isAvailable(): Boolean = runCatching {
        val model = newModel()
        try {
            model.prepareInferenceEngine()
            true
        } finally {
            model.close()
        }
    }.getOrDefault(false)

    override suspend fun generate(prompt: String): LlmResult {
        val model = runCatching { newModel() }.getOrElse { return LlmResult.Unavailable(it.message ?: "init failed") }
        return try {
            val text = model.generateContent(prompt).text
            if (text.isNullOrBlank()) LlmResult.Unavailable("empty response") else LlmResult.Text(text)
        } catch (t: Throwable) {
            LlmResult.Unavailable(t.message ?: "aicore generation failed")
        } finally {
            runCatching { model.close() }
        }
    }
}
```
> If the AICore API names differ at compile time (e.g. `prepareInferenceEngine`), adjust to the resolved SDK surface; the fallback semantics (any failure → Unavailable) must remain.

- [ ] **Step 2: `di/ReasoningModule.kt`:**

```kotlin
package dev.sathwik.atlas.feature.reasoning.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.sathwik.atlas.feature.reasoning.llm.AiCoreLlmEngine
import dev.sathwik.atlas.feature.reasoning.llm.LlmEngine
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ReasoningModule {
    @Provides
    @Singleton
    fun llmEngine(@ApplicationContext context: Context): LlmEngine = AiCoreLlmEngine(context)
}
```

- [ ] **Step 3:** `app/build.gradle.kts` — add `implementation(project(":feature:reasoning"))`.

- [ ] **Step 4: Full verify:** `./gradlew test assembleDebug --stacktrace` → BUILD SUCCESSFUL, APK present, all tests pass.

- [ ] **Step 5: Commit + merge:**

```bash
git add feature/reasoning/src/main/kotlin/dev/sathwik/atlas/feature/reasoning/llm/AiCoreLlmEngine.kt feature/reasoning/src/main/kotlin/dev/sathwik/atlas/feature/reasoning/di app/build.gradle.kts
git commit -m "feat(reasoning): add AICore Gemini Nano engine and Hilt module; wire into app"
```

---

## Phase 3 Done When

- `PlanParser` converts validated LLM JSON → `Plan`, dropping unknown skills/actions (tested).
- `HeuristicPlanner` deterministically maps recognisable requests → `Plan` (tested).
- `Planner` uses the engine when available, falls back to heuristic, and asks for clarification otherwise (tested with `FakeLlmEngine`).
- `AiCoreLlmEngine` compiles against the real AICore SDK and degrades to Unavailable when Nano is absent.
- `./gradlew test assembleDebug` green.

## Self-Review (author)

- **Spec coverage:** §5.2 intent parser + planner ✅; on-device LLM via AICore ✅ (with strict-local heuristic fallback per the user's decision); JSON plan output ✅; clarifying-question-on-ambiguity ✅; memory-snippet enrichment hook ✅ (PromptBuilder takes snippets — memory layer wired in Phase 5). Cloud fallback intentionally **omitted** (zero-cloud).
- **Placeholder scan:** none. AiCore API method names flagged as the one execution-time risk.
- **Type consistency:** `LlmEngine`/`LlmResult`, `PlanParseResult`, `PlanOutcome`, `SkillInfo` consistent across parser, planner, engine, tests. `Plan`/`ActionStep` reused from `:core:model`.
