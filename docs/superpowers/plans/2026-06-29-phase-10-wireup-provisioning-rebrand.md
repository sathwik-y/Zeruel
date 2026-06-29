# Phase 10 — Wire-up + Provisioning + Rebrand (Atlas → Zeruel) Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans (inline) to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Turn the compiling scaffold into a verified, sideloadable, end-to-end working app named **Zeruel**: voice/text → plan → trust-gated execution → ledger → spoken/visible reply, with on-device model provisioning and an MCP server you can start.

**Architecture:** Close the 7 verified wiring gaps with integration code behind interfaces (Fake* unit-tested on JVM), then a mechanical full rename to `dev.sathwiky.zeruel`. New cross-feature seams use the existing ports/adapters pattern (interface in `:feature:assistant`/`:core:model`, impl in `:app`). The trust ladder is enforced by a pure `TrustGate` consulted in both the orchestrator and the MCP execute adapter.

**Tech Stack:** Kotlin, Jetpack Compose (M3), Hilt, Room (+SQLCipher), Coroutines/Flow, Ktor CIO (MCP), Vosk (voice), ONNX Runtime + MiniLM (memory), Android TextToSpeech.

## Global Constraints
- Native Kotlin + Compose; Gradle multi-module + convention plugins (`build-logic`). minSdk 34, targetSdk/compileSdk 35. Target device: Galaxy S23 (arm64-v8a only).
- **Strictly on-device. ZERO cloud / account / telemetry.** A capability that can't run locally degrades or disables.
- Build/verify loop (PowerShell, set JAVA_HOME each call; **no `clean`** — Windows file lock):
  `$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat test assembleDebug --console=plain`
  Confirm new tests actually ran via `**/build/test-results/**/*.xml`, not just "BUILD SUCCESSFUL".
- Commits: many small atomic commits, conventional prefixes (`feat:`/`fix:`/`build:`/`docs:`/`test:`/`refactor:`), **NO AI/Claude signature**. Work on a `topic-<name>` branch; `git merge --no-ff` to `main` per task/cluster.
- Dependency rule: features → core, never core → feature. The ONLY feature→feature crossings allowed are from `:feature:assistant` (composition root).
- Post-rename naming: package base `dev.sathwiky.zeruel`; classes `Zeruel*`; display name "Zeruel"; hotword "hey zeruel"; app domain `zeruel.sathwiky.dev`.

---

## Task ordering & branches
1. **T1 Rebrand** (branch `topic-rebrand`) — mechanical, merge first so all later code is born in `dev.sathwiky.zeruel`. *All code below uses post-rename names.*
2. **T2–T4 Trust ladder** (branch `topic-trust`)
3. **T5–T6 Voice → orchestrator + tap-to-talk** (branch `topic-voice-wireup`)
4. **T7 Model provisioning** (branch `topic-provisioning`)
5. **T8–T9 Permissions/onboarding + start services** (branch `topic-enablement`)
6. **T10–T11 De-stub MCP execute_skill + read_screen** (branch `topic-mcp-destub`)
7. **T12–T13 Surface learner/skills + Home status** (branch `topic-advanced-ui`)
8. **T14–T15 Landing + README/demo** (branch `topic-landing`)
9. **T16 Final verification**

---

## File Structure (new + modified)

**New (logic / Android):**
- `core/model/.../trust/TrustGate.kt` — pure gate (`TrustDecision`, `evaluate`).
- `core/model/.../trust/SkillTrustSource.kt` — `fun interface` consumed by orchestrator + adapter.
- `core/data/.../repo/SkillRepository.kt` — trust read/write + seed + stream; entity↔record mappers.
- `core/common/.../io/ModelArchive.kt` — pure unzip-flatten util (JVM-tested).
- `app/.../app/voice/VoiceAssistantBridge.kt` — transcripts → engine → speaker (JVM-tested with fakes).
- `app/.../app/voice/Speaker.kt` (+ `AndroidSpeaker`) — TTS wrapper (interface JVM-tested).
- `app/.../app/voice/AppSpeechInput.kt` — `SpeechInput` impl wrapping `VoskSttEngine`.
- `app/.../app/trust/AppSkillTrustSource.kt` — registry + SkillRepository.
- `app/.../app/provision/AppModelProvisioning.kt` — `ModelProvisioning` impl.
- `app/.../app/startup/SkillSeeder.kt` — seeds builtin skills at startup.
- `app/.../app/di/AppWiringModule.kt` — binds the new ports.
- `feature/assistant/.../ModelProvisioning.kt`, `.../SpeechInput.kt` — ports (interfaces).
- `feature/mcp/.../server/McpService.kt` — foreground service hosting `KtorMcpServer`.

**Modified:** every module (rename T1); `ZeruelOrchestrator`, `AssistantEngine`, `AssistantModule`, `ConversationViewModel/Screen`, `SettingsViewModel/Screen`, `HomeViewModel/Screen`, `AccessibilityController` (+ service + Fake), `Adapters.kt` (execute/screen), `feature/mcp` + `app` manifests, `app/build.gradle.kts` (assets/none), README, `landing/*`.

---

## Task 1: Full rebrand Atlas → Zeruel (`dev.sathwiky.zeruel`)

**Rationale:** 1101 occurrences of `dev.sathwik.atlas` across 185 files, 10 module namespaces, `applicationId`, `rootProject.name`, 21 `Atlas*` identifiers, 4 user-facing strings. Mechanical; gate = build stays green + grep clean. **Exclude from rename:** `.git/`, all `build/` dirs, `docs/superpowers/**` (dated historical plans/specs), `atlas-android-assistant-spec.md`, and the memory dir (outside repo). README + landing ARE included.

**Files:** all module `src/`, all `build.gradle.kts`, `settings.gradle.kts`, all `AndroidManifest.xml`, `res/values/*.xml`, `README.md`, `landing/*`.

- [ ] **Step 1: Baseline green.** Run the build loop; confirm BUILD SUCCESSFUL + 102 tests. (Don't proceed from red.)

- [ ] **Step 2: Move package directories** (preserve history with `git mv`). For each module source root that contains `dev/sathwik/atlas`, move to `dev/sathwiky/zeruel`. Bash (Git Bash):
```bash
cd /d/Projects/androidassistant
for d in $(find . -type d -path '*/dev/sathwik/atlas' -not -path './*/build/*'); do
  newd="$(echo "$d" | sed 's#/dev/sathwik/atlas#/dev/sathwiky/zeruel#')"
  mkdir -p "$(dirname "$newd")"
  git mv "$d" "$newd"
done
```

- [ ] **Step 3: Replace package string + lowercase brand** across tracked text files (exclude historical docs/spec):
```bash
cd /d/Projects/androidassistant
git ls-files '*.kt' '*.kts' '*.xml' '*.md' '*.html' '*.css' '*.js' \
  ':!:docs/superpowers/**' ':!:atlas-android-assistant-spec.md' \
| xargs sed -i \
    -e 's/dev\.sathwik\.atlas/dev.sathwiky.zeruel/g' \
    -e 's/atlas_voice/zeruel_voice/g' \
    -e 's/hey atlas/hey zeruel/g' \
    -e 's/atlas_/zeruel_/g'   # MCP key prefix in McpClientRepository
```

- [ ] **Step 4: Replace identifiers + capitalized brand** (`Atlas` → `Zeruel`) in the same fileset (handles `Atlas*` classes, `Theme.Atlas`, `rootProject.name = "Atlas"`, `app_name`, accessibility label, prose):
```bash
git ls-files '*.kt' '*.kts' '*.xml' '*.md' '*.html' '*.css' '*.js' \
  ':!:docs/superpowers/**' ':!:atlas-android-assistant-spec.md' \
| xargs sed -i 's/Atlas/Zeruel/g'
```

- [ ] **Step 5: Update build namespaces + ids.** Verify (sed already changed them): 10 `namespace = "dev.sathwiky.zeruel..."`, `applicationId = "dev.sathwiky.zeruel"`, `rootProject.name = "Zeruel"`. Manually fix `app_name` if it became "Zeruel" (good) and the notification text `Say "Hey Zeruel"…` reads naturally.

- [ ] **Step 6: Grep clean.** All must return nothing (outside excluded paths):
```bash
git grep -n 'dev\.sathwik\.atlas' -- ':!:docs/superpowers/**'
git grep -nw 'Atlas' -- ':!:docs/superpowers/**' ':!:atlas-android-assistant-spec.md'
git grep -nw 'atlas' -- ':!:docs/superpowers/**' ':!:atlas-android-assistant-spec.md'
```

- [ ] **Step 7: Build green.** Run the build loop. Expect BUILD SUCCESSFUL + 102 tests still pass (test classes renamed `Zeruel*Test`). Fix any stragglers the greps missed (e.g., a file path in a manifest `android:name=".ZeruelApplication"`).

- [ ] **Step 8: Commit** (a few logical commits is fine, e.g. dirs+package, then identifiers, then strings):
```bash
git add -A && git commit -m "refactor: rename project Atlas → Zeruel (dev.sathwiky.zeruel namespace, app name, hotword)"
```

**Post-rename identifier map (for reference in later tasks):** `ZeruelApplication`, `ZeruelOrchestrator`, `ZeruelApp`, `ZeruelDestination`, `ZeruelAccessibilityService`, `ZeruelDatabase`, `ZeruelTheme`, `ZeruelResult`, `ZeruelClock`, `ZeruelJson`, `Theme.Zeruel`, colors `Zeruel*`.

---

## Task 2: Trust gate (pure) + SkillTrustSource + SkillRepository

**Files:**
- Create `core/model/src/main/kotlin/dev/sathwiky/zeruel/core/model/trust/TrustGate.kt`
- Create `core/model/.../trust/SkillTrustSource.kt`
- Test `core/model/src/test/kotlin/dev/sathwiky/zeruel/core/model/trust/TrustGateTest.kt`
- Create `core/data/.../repo/SkillRepository.kt`
- Test `core/data/src/test/.../SkillRepositoryTest.kt` (+ a `FakeSkillDao`)

**Interfaces produced:**
- `enum class TrustDecision { ALLOW, NEEDS_CONFIRMATION, DENY }`
- `object TrustGate { fun evaluate(level: TrustLevel, trigger: TriggerType, confirmed: Boolean): TrustDecision }`
- `fun interface SkillTrustSource { suspend fun trustLevel(skill: String): TrustLevel }`
- `SkillRepository`: `suspend fun trustLevelForPackage(pkg: String): TrustLevel`, `suspend fun setTrustForPackage(pkg, level)`, `suspend fun seedIfAbsent(record: SkillRecord)`, `fun stream(): Flow<List<SkillRecord>>`

- [ ] **Step 1: Failing test — TrustGate rule matrix.**
```kotlin
package dev.sathwiky.zeruel.core.model.trust
import dev.sathwiky.zeruel.core.model.TriggerType
import dev.sathwiky.zeruel.core.model.TrustLevel
import kotlin.test.Test
import kotlin.test.assertEquals

class TrustGateTest {
    @Test fun askEveryTime_localUnconfirmed_needsConfirmation() =
        assertEquals(TrustDecision.NEEDS_CONFIRMATION,
            TrustGate.evaluate(TrustLevel.ASK_EVERY_TIME, TriggerType.TEXT, confirmed = false))
    @Test fun askEveryTime_localConfirmed_allows() =
        assertEquals(TrustDecision.ALLOW,
            TrustGate.evaluate(TrustLevel.ASK_EVERY_TIME, TriggerType.VOICE, confirmed = true))
    @Test fun autoNotify_local_allows() =
        assertEquals(TrustDecision.ALLOW,
            TrustGate.evaluate(TrustLevel.AUTO_NOTIFY, TriggerType.TEXT, confirmed = false))
    @Test fun mcp_belowRemote_denied() =
        assertEquals(TrustDecision.DENY,
            TrustGate.evaluate(TrustLevel.AUTO_SILENT, TriggerType.MCP, confirmed = true))
    @Test fun mcp_autoRemote_allows() =
        assertEquals(TrustDecision.ALLOW,
            TrustGate.evaluate(TrustLevel.AUTO_REMOTE, TriggerType.MCP, confirmed = false))
}
```
- [ ] **Step 2: Run → FAIL** (`:core:model:test`).
- [ ] **Step 3: Implement TrustGate + SkillTrustSource.**
```kotlin
// TrustGate.kt
package dev.sathwiky.zeruel.core.model.trust
import dev.sathwiky.zeruel.core.model.TriggerType
import dev.sathwiky.zeruel.core.model.TrustLevel

enum class TrustDecision { ALLOW, NEEDS_CONFIRMATION, DENY }

/** The single place the trust ladder is enforced. Pure + deterministic. */
object TrustGate {
    fun evaluate(level: TrustLevel, trigger: TriggerType, confirmed: Boolean): TrustDecision {
        if (trigger == TriggerType.MCP) {
            return if (level == TrustLevel.AUTO_REMOTE) TrustDecision.ALLOW else TrustDecision.DENY
        }
        return when (level) {
            TrustLevel.ASK_EVERY_TIME ->
                if (confirmed) TrustDecision.ALLOW else TrustDecision.NEEDS_CONFIRMATION
            else -> TrustDecision.ALLOW
        }
    }
}
```
```kotlin
// SkillTrustSource.kt
package dev.sathwiky.zeruel.core.model.trust
import dev.sathwiky.zeruel.core.model.TrustLevel
/** Resolves a skill's current trust level (default ASK_EVERY_TIME when unknown). */
fun interface SkillTrustSource { suspend fun trustLevel(skill: String): TrustLevel }
```
- [ ] **Step 4: Run → PASS.**
- [ ] **Step 5: Commit** `feat(model): add TrustGate + SkillTrustSource for trust-ladder enforcement`.

- [ ] **Step 6: SkillRepository test** (read current `SkillRecord` in `core/model/.../Records.kt` first; add `FakeSkillDao` implementing `SkillDao` with an in-memory map). Tests: default `ASK_EVERY_TIME` when pkg absent; returns stored level; `setTrustForPackage` updates; `seedIfAbsent` inserts once and is idempotent.
- [ ] **Step 7: Run → FAIL.**
- [ ] **Step 8: Implement `SkillRepository`** with `SkillEntity.toRecord()` / `SkillRecord.toEntity()` mappers (mirror the field mapping LocalSkillCatalog already does), default trust parsing via `runCatching { TrustLevel.valueOf(it.trustLevel) }`.
- [ ] **Step 9: Run → PASS. Commit** `feat(data): add SkillRepository (trust read/write, seed, stream)`.

---

## Task 3: Enforce the trust ladder in the orchestrator

**Files:** Modify `feature/assistant/.../AssistantEngine.kt`, `.../orchestrator/ZeruelOrchestrator.kt`, `.../di/AssistantModule.kt`; test `.../ZeruelOrchestratorTest.kt`.

**Interface change:** `AssistantEngine.handle(input: String, trigger: TriggerType = TriggerType.TEXT, confirmed: Boolean = false): AssistantReply`. Orchestrator gains `private val trustSource: SkillTrustSource` (constructor param before the `memorySnippets` lambda).

**Behavior:** Before executing, compute `TrustGate.evaluate(trustSource.trustLevel(step.skill), trigger, confirmed)` for every planned step. If any `DENY` → reply with the denial reason, `Outcome.REQUIRES_MANUAL`, ledger it, execute nothing. Else if any `NEEDS_CONFIRMATION` → reply `"About to: <skill.action…>. Confirm to run."`, `REQUIRES_MANUAL`, ledger a `AWAITING_CONFIRMATION` entry, execute nothing. Else execute all steps as today.

- [ ] **Step 1: Failing tests** (extend existing `ZeruelOrchestratorTest`, using a fake `SkillTrustSource`):
  - ASK_EVERY_TIME + TEXT + confirmed=false → outcome REQUIRES_MANUAL, message contains "Confirm", **ladder NOT called**.
  - ASK_EVERY_TIME + TEXT + confirmed=true → executes (ladder called), outcome COMPLETED.
  - AUTO_NOTIFY + TEXT → executes.
  - non-AUTO_REMOTE + MCP → REQUIRES_MANUAL, ladder NOT called.
- [ ] **Step 2: Run → FAIL.**
- [ ] **Step 3: Implement.** Add `confirmed` to `handle`; insert the gate evaluation between `PlanOutcome.Planned` and the execution map. Keep `toExecutionStep`/`deriveOutcome`/`summarize`; add a `gatedReply(...)` builder. Update `AssistantModule.orchestrator` to pass the injected `SkillTrustSource` (bound in `:app`, Task 10 wiring) — until then, provide a temporary `SkillTrustSource { TrustLevel.ASK_EVERY_TIME }` default in DI? No: add the `@Binds`/`@Provides` for `SkillTrustSource` in `:app` AppWiringModule in this task's DI step so the graph compiles. (Implement `AppSkillTrustSource` now — see Task 10 Step for code; it only needs `DriverRegistry` + `SkillRepository`, both already in the graph.)
- [ ] **Step 4: Run → PASS** (orchestrator tests + full `:feature:assistant:test`).
- [ ] **Step 5: Commit** `feat(assistant): enforce trust ladder before executing (confirm/deny gate)`.

---

## Task 4: Confirmation flow in the Chat UI

**Files:** Modify `feature/assistant/.../ui/chat/ConversationViewModel.kt`, `.../ui/chat/ConversationScreen.kt`; test `.../ConversationViewModelTest.kt`.

**Behavior:** When a reply is `Outcome.REQUIRES_MANUAL` from a confirmation prompt, keep the last user input as `pendingInput`; expose `confirmPending()` (re-calls `engine.handle(pendingInput, TriggerType.TEXT, confirmed = true)`) and `cancelPending()`. The screen shows a "Confirm & run" / "Cancel" row under the prompt while `pendingInput != null`.

- [ ] **Step 1: Failing test** — with a `FakeAssistantEngine` that returns REQUIRES_MANUAL first then COMPLETED on confirmed: `send("…")` sets `pendingInput`; `confirmPending()` clears it and appends a COMPLETED reply.
- [ ] **Step 2: Run → FAIL.**
- [ ] **Step 3: Implement** VM (`ConversationUiState` gains `awaitingConfirmation: Boolean`; store `pendingInput`; `confirmPending()`/`cancelPending()`). Only treat REQUIRES_MANUAL as confirmable when message starts with "About to:".
- [ ] **Step 4: Run → PASS.**
- [ ] **Step 5: Screen** — add a Row with `Button("Confirm & run")` → `viewModel.confirmPending()` and `OutlinedButton("Cancel")` → `viewModel.cancelPending()`, shown when `state.awaitingConfirmation`. **Step 6: Build green. Commit** `feat(assistant): chat confirm/cancel flow for ASK_EVERY_TIME actions`.

---

## Task 5: Voice → orchestrator bridge + Speaker (gap 1)

**Files:**
- Create `app/.../app/voice/Speaker.kt` (interface + `AndroidSpeaker`), `app/.../app/voice/VoiceAssistantBridge.kt`.
- Test `app/src/test/.../voice/VoiceAssistantBridgeTest.kt` (+ enable `:app` unit tests).
- Modify `app/.../ZeruelApplication.kt` to start the bridge; add the bridge + speaker to DI.

**Interfaces produced:**
- `interface Speaker { suspend fun speak(text: String); fun shutdown() }`
- `class VoiceAssistantBridge(transcripts: Flow<String>, engine: AssistantEngine, speaker: Speaker) { suspend fun run() }` — collects transcripts → `engine.handle(t, TriggerType.VOICE)` → `speaker.speak(reply.message)`.

- [ ] **Step 1: Failing test** — feed a `MutableSharedFlow<String>` one transcript; a `FakeSpeaker` records spoken text; a `FakeAssistantEngine` returns `AssistantReply("Done.", COMPLETED)`. Assert the speaker received "Done.". (Run `bridge.run()` in a cancellable scope; emit; advance; cancel.)
- [ ] **Step 2: Run → FAIL.**
- [ ] **Step 3: Implement** `VoiceAssistantBridge.run()` = `transcripts.collect { t -> runCatching { engine.handle(t, TriggerType.VOICE) }.getOrNull()?.let { speaker.speak(it.message) } }`. Implement `AndroidSpeaker(@ApplicationContext context)` over `android.speech.tts.TextToSpeech` (init latch; `speak(QUEUE_FLUSH)`); compile-verified.
- [ ] **Step 4: Run → PASS.**
- [ ] **Step 5: Wire** — provide `Speaker` (AndroidSpeaker) + `VoiceAssistantBridge` in `AppWiringModule` (bridge needs `voicePipeline.transcripts`; inject `VoicePipeline`). In `ZeruelApplication.onCreate`, launch an app-scoped coroutine `applicationScope.launch { bridge.run() }`. Add a `CoroutineScope` provider (SupervisorJob + Dispatchers.Default).
- [ ] **Step 6: Build green. Commit** `feat(app): bridge voice transcripts → assistant → text-to-speech reply`.

---

## Task 6: Tap-to-talk mic path (deterministic voice demo)

**Rationale:** Vosk's small lexicon won't reliably spot the coined word "zeruel", so the demo needs a button-triggered STT path independent of the hotword.

**Files:**
- Create `feature/assistant/.../SpeechInput.kt` (`interface SpeechInput { suspend fun listenOnce(): String; suspend fun isAvailable(): Boolean }`).
- Create `app/.../app/voice/AppSpeechInput.kt` (wraps `VoskSttEngine`), bind in `AppWiringModule`.
- Modify `ConversationViewModel` (+ inject `SpeechInput`, add `listen()` → transcribe → `send(...)`), `ConversationScreen` (mic `IconButton`).

- [ ] **Step 1: Failing VM test** — `FakeSpeechInput` returns "hello"; `listen()` results in a user message "hello" + an assistant reply (reuse FakeAssistantEngine). **Step 2: FAIL → Step 3: Implement** (`listen()` sets a `listening` flag, calls `speechInput.listenOnce()`, then `send(text)`). **Step 4: PASS.**
- [ ] **Step 5:** `AppSpeechInput(sttEngine: SttEngine)` → `listenOnce() = stt.transcribe()`. Add mic `IconButton(Icons.Filled.Mic)` to the chat input row. **Step 6: Build green. Commit** `feat(assistant): tap-to-talk mic input in chat`.

---

## Task 7: Model provisioning UX (gap 7 — the test-readiness unblock)

**Decision:** No bundling (the ~23 MB MiniLM + ~50 MB Vosk binaries are unavailable in-repo; honest + zero-cloud). Provide **SAF import** of user-supplied model zips into `filesDir/vosk-model` and `filesDir/minilm`, surfaced in Settings, then re-index memory. (Memory keyword/FTS search already works without MiniLM; import upgrades it to semantic.)

**Files:**
- Create `core/common/.../io/ModelArchive.kt` (pure unzip-flatten) + test `core/common/src/test/.../ModelArchiveTest.kt`.
- Create `feature/assistant/.../ModelProvisioning.kt` (port).
- Create `app/.../app/provision/AppModelProvisioning.kt` (impl), bind in `AppWiringModule`.
- Modify `SettingsViewModel` + `SettingsScreen` (Models section with SAF launchers).

**Produced:**
- `object ModelArchive { fun unzipFlattened(zip: InputStream, targetDir: File) }` — extracts entries; if all entries share one top-level dir, strips it so `targetDir/<files>` is flat. Guards against zip-slip (reject `..`).
- `interface ModelProvisioning { fun voiceInstalled(): Boolean; fun memoryInstalled(): Boolean; suspend fun importVoice(uri: Uri): Boolean; suspend fun importMemory(uri: Uri): Boolean; suspend fun reindexMemory(): Int }`

- [ ] **Step 1: Failing ModelArchive test** — build an in-memory zip (`ZipOutputStream`) with `model/am/x.txt` + `model/conf/y.txt`; `unzipFlattened` into a temp dir; assert `targetDir/am/x.txt` exists (top-level `model/` stripped). Add a zip-slip case asserting it throws.
- [ ] **Step 2: FAIL → Step 3: Implement** `ModelArchive.unzipFlattened`. **Step 4: PASS. Commit** `feat(common): add ModelArchive unzip-flatten util`.
- [ ] **Step 5: Implement** `AppModelProvisioning(@ApplicationContext ctx, vosk: VoskModelProvider, minilm: MiniLmModelProvider, indexer: MemoryIndexer)`: `importVoice` opens the SAF `Uri`, `ModelArchive.unzipFlattened` into `vosk.modelDir`; `importMemory` into `minilm.dir`; `reindexMemory` = `indexer.indexAll()`. Add `implementation(project(":feature:voice"))` to `feature/assistant/build.gradle.kts` is **not** needed (port lives in assistant, impl in app). Bind `ModelProvisioning` in `AppWiringModule`.
- [ ] **Step 6: Settings UI** — inject `ModelProvisioning`; a "Models" `Card` showing Voice/Memory installed status + two `OutlinedButton`s using `rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument())` (mime `["application/zip"]`); on result → VM `importVoice/importMemory(uri)` → refresh status → on memory import success, `reindexMemory()` + snackbar. **Step 7: Build green. Commit** `feat(app): first-run SAF model import (voice + memory) in Settings`.

---

## Task 8: Runtime permissions + onboarding

**Files:** Modify `MainActivity.kt` (request POST_NOTIFICATIONS, RECORD_AUDIO, READ_SMS via `registerForActivityResult(RequestMultiplePermissions())`), `SettingsScreen/ViewModel` (a "Permissions & services" section with: grant status, "Enable accessibility" → `Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)`, "Ignore battery optimization" → `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`).

- [ ] **Step 1:** Add a permission-request launcher in `MainActivity` fired once on first resume. **Step 2:** Settings section with deep-link buttons (use `LocalContext`). **Step 3: Build green. Commit** `feat(app): runtime permission requests + accessibility/battery deep-links`. *(No unit test — pure Android glue; verify on device.)*

---

## Task 9: Start VoiceService + MCP foreground service from Settings (gap 2)

**Files:**
- Create `feature/mcp/src/main/kotlin/dev/sathwiky/zeruel/feature/mcp/server/McpService.kt` (mirror `VoiceService`, hosts `KtorMcpServer`).
- Modify `feature/mcp/src/main/AndroidManifest.xml` (add FGS perms + `<service>`).
- Modify `SettingsScreen/ViewModel` (two switches: "Voice listening (Hey Zeruel)" → start/stop `VoiceService`; "MCP server (LAN :8765)" → start/stop `McpService`).

- [ ] **Step 1: McpService** — `@AndroidEntryPoint class McpService : Service()` injecting `KtorMcpServer`; `onCreate` → `startForeground(id, notif, FOREGROUND_SERVICE_TYPE_SPECIAL_USE)` + `server.start()`; `onDestroy` → `server.stop()`. Notification channel "zeruel_mcp", text "MCP server on :8765".
- [ ] **Step 2: Manifest** (`feature/mcp`):
```xml
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
<uses-permission android:name="android.permission.FOREGROUND_SERVICE_SPECIAL_USE" />
<uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
<application>
  <service android:name=".server.McpService" android:exported="false"
           android:foregroundServiceType="specialUse">
    <property android:name="android.app.PROPERTY_SPECIAL_USE_FGS_SUBTYPE"
              android:value="Local MCP server exposing on-device skills over the user's LAN (sideload-only)." />
  </service>
</application>
```
- [ ] **Step 3:** Settings switches start/stop services via `context.startForegroundService(Intent(context, …::class.java))` / `context.stopService(…)`. Keep toggle state in `SettingsViewModel` (simple StateFlow; not persisted in V1). **Step 4: Build green. Commit** `feat(mcp): foreground McpService + Settings toggles to start voice/MCP`.

---

## Task 10: De-stub `execute_skill` (gaps 3 + 5 unified)

**Files:** Create `app/.../app/trust/AppSkillTrustSource.kt` (if not already from Task 3); modify `app/.../app/mcp/Adapters.kt` (`ExecuteSkillAdapter`); modify `AppWiringModule`/`AppMcpModule`; test `app/src/test/.../ExecuteSkillAdapterTest.kt`.

**`AppSkillTrustSource`:**
```kotlin
class AppSkillTrustSource @Inject constructor(
    private val registry: DriverRegistry,
    private val skills: SkillRepository,
) : SkillTrustSource {
    override suspend fun trustLevel(skill: String): TrustLevel {
        val pkg = registry.forSkill(skill)?.packageName ?: return TrustLevel.ASK_EVERY_TIME
        return skills.trustLevelForPackage(pkg)
    }
}
```

**`ExecuteSkillAdapter` (new):** inject `ActionLadder`, `SkillTrustSource`, `LedgerRepository`. On `execute(skill, action, params)`: evaluate `TrustGate.evaluate(trustSource.trustLevel(skill), TriggerType.MCP, confirmed=false)`. If `ALLOW` → `actionLadder.execute(ActionStep(skill, action, params))`, map `ActionResult` → `ExecutionSummary` (Success→"completed", Failure→"failed", etc.), ledger with real tier/status. Else → ledger REQUIRES_MANUAL + return `ExecutionSummary("requires_manual", "Raise '$skill' trust to AUTO_REMOTE to allow remote execution.")`.

- [ ] **Step 1: Failing test** (`:app` unit test; build a real `ActionLadder(registry, { fakeController })` with a fake driver, a fake `SkillTrustSource`): AUTO_REMOTE → executes (status "completed"); ASK_EVERY_TIME → "requires_manual", ladder NOT invoked.
- [ ] **Step 2: FAIL → Step 3: Implement** adapter + bind `SkillTrustSource` to `AppSkillTrustSource` in `AppWiringModule`. Ensure `:app` test source set is enabled.
- [ ] **Step 4: PASS. Commit** `feat(mcp): execute_skill runs through action ladder under trust gate (AUTO_REMOTE for MCP)`.

---

## Task 11: De-stub `read_screen` (gap 4)

**Files:** Modify `feature/actions/.../control/AccessibilityController.kt` (+`ZeruelAccessibilityService`, +`FakeAccessibilityController`), `app/.../app/mcp/Adapters.kt` (`ScreenReaderAdapter`); test the adapter.

**Interface change:** add `suspend fun snapshotText(): String` to `AccessibilityController`. Service impl walks `rootInActiveWindow`, depth-first, collecting non-blank `text`/`contentDescription` into newline-joined lines (cap depth/à count). Fake returns a canned string. `ScreenReaderAdapter` calls `ZeruelAccessibilityService.instance?.snapshotText()` and falls back to the existing message when null.

- [ ] **Step 1:** Add `snapshotText()` to interface + `FakeAccessibilityController` (returns e.g. `"[home screen]\nWhatsApp\nSettings"`). Implement in service (recursive collector helper). **Step 2: Build green** (existing driver tests still pass; Fake now satisfies the interface).
- [ ] **Step 3: Adapter test** — `ScreenReaderAdapter` given a controller provider returning the fake → returns the canned snapshot; null provider → fallback message. Inject `controllerProvider: () -> AccessibilityController?` (provide `{ ZeruelAccessibilityService.instance }` in DI, matching the ActionLadder pattern). **Step 4: Implement → PASS. Commit** `feat(mcp): read_screen returns a live accessibility snapshot`.

---

## Task 12: Surface learner + skills/trust + macros in Settings (gap 6)

**Files:** Modify `SettingsViewModel/Screen`; add `LearnerRepository.updateStatus`; create an `AssetSkillManifestSource` (bundled `assets/skills/seed.json`) + provide it in `LearnerModule`; inject `SuggestionEngine`, `LearnerRepository`, `LocalSkillCatalog`, `SkillRepository`, `LedgerRepository`, `MacroRecorder` into the VM.

**Behavior:**
- **Improve (learner):** "Analyze activity" button → `SuggestionEngine.analyze(ledger.stream().first())` → `LearnerRepository.save(...)`; list `pending()` with Accept/Dismiss (`updateStatus(id, "accepted"/"rejected")`).
- **Skills & trust:** list `SkillRepository.stream()` rows with a trust dropdown (`setTrustForPackage`) — this surfaces and *controls* the trust ladder; list `LocalSkillCatalog.available()` with Install.
- **Macros (minimal):** a "Record macro" toggle (start/stop `MacroRecorder`); on stop, persist the `Macro` as a `USER_RECORDED` `SkillRecord` (plan JSON in `manifestJson`) via `LocalSkillCatalog.install`. *(Replay is out of V1 scope; recording + listing demonstrates the loop.)*

- [ ] **Step 1:** Add `LearnerRepository.updateStatus(id, status)` (+ DAO query) — TDD with a fake DAO if practical, else minimal. **Step 2:** `AssetSkillManifestSource` reads `assets/skills/seed.json` (one sample YAML-driver skill) → `List<SkillRecord>`; provide in `LearnerModule`. **Step 3:** Extend `SettingsViewModel` with the flows/actions above. **Step 4:** Extend `SettingsScreen` with three `Card` sections. **Step 5: Build green.** Commit granularly: `feat(learner): persist suggestion status + asset manifest source`, then `feat(assistant): surface learner/skills/trust/macros in Settings`.

---

## Task 13: Home dashboard real status

**Files:** Modify `HomeViewModel`/`HomeScreen`. Add live status: voice model installed, memory model installed, memory entry count (`MemoryStore.all().size` via a count), ledger count (already present), services running. Quick actions: open Chat, open Settings.

- [ ] **Step 1:** Extend `HomeViewModel` (inject `ModelProvisioning`, `MemoryStore`); expose a `HomeStatus` StateFlow. **Step 2:** Render status chips + counts on `HomeScreen`. **Step 3: Build green. Commit** `feat(assistant): live system status on Home`.

---

## Task 14: Landing page full upgrade + rebrand (product ask)

**Files:** `landing/index.html`, `landing/styles.css`, `landing/app.js`.

**Scope (per Sathwik):** rebrand to Zeruel (domain `zeruel.sathwiky.dev`); punch up hero + messaging (lead with privacy + "drives your phone, no cloud"); add an **Install + demo** section (sideload steps: download APK → enable accessibility → import models → grant mic/SMS; plus a demo-video placeholder block); visual refresh while keeping the "device-at-night" instrument-panel identity (deep blue-slate + amber, Space Grotesk + IBM Plex, animated hash-chain ledger). Respect `prefers-reduced-motion`.

- [ ] **Step 1:** Invoke the `frontend-design` skill for direction. **Step 2:** Rework `index.html` structure (hero, wedge, how-it-works, install+demo, security, footer). **Step 3:** Refresh `styles.css`. **Step 4:** Keep/extend `app.js` scroll-reveal + ledger animation. **Step 5:** Open in a browser to eyeball (no Gradle impact). **Commit** granularly: `feat(landing): rebrand to Zeruel`, `feat(landing): hero + install/demo sections`, `style(landing): visual refresh`.

---

## Task 15: README + demo script + model-sourcing docs

**Files:** `README.md`, `docs/demo-script.md`.

- [ ] **Step 1:** Rebrand README; add a **Models** section (where to get the Vosk small-en model zip + a MiniLM-L6-v2 ONNX/vocab zip, and the in-app import steps); update sideload + accessibility steps; note the trust-confirm flow and tap-to-talk. **Step 2:** Update `docs/demo-script.md` to the Zeruel flow (text→WhatsApp with confirm, tap-to-talk voice, SMS memory search). **Commit** `docs: rebrand + model-import + demo refresh`.

---

## Task 16: Final verification

- [ ] **Step 1:** Full build loop green; confirm test count increased over 102 via `**/build/test-results/**/*.xml`. **Step 2:** `git grep` clean for `atlas`/`Atlas`/`dev.sathwik.atlas` outside excluded paths. **Step 3:** Confirm `app-debug.apk` is produced; note size. **Step 4:** Write the on-device smoke checklist into `docs/demo-script.md` (enable accessibility, import models, "message X on WhatsApp" → confirm → ledger entry; tap-to-talk; SMS search; start MCP + curl from laptop). **Step 5:** Update memory (`zeruel-rename-and-phase10`, `atlas-architecture`, `atlas-project`) to reflect the wired state. **Commit** `docs: phase-10 verification + on-device smoke checklist`.

---

## Self-Review notes
- **Spec coverage:** gaps 1–7 → T5/T6 (voice), T9 (MCP start), T10 (execute_skill), T11 (read_screen), T2–T4 (trust), T12 (learner/macro/marketplace), T7 (provisioning). Rename → T1. Landing → T14. Enablement (perms/services) → T8/T9. ✔
- **Type consistency:** `AssistantEngine.handle(input, trigger, confirmed)` used in T3/T4/T5/T6; `SkillTrustSource.trustLevel(skill)` in T2/T3/T10; `ModelProvisioning` in T7/T13; `TrustGate.evaluate` in T2/T3/T10. ✔
- **Known device-only (compile-verified, S23-proven):** TTS, mic/Vosk, ONNX, accessibility snapshot/tap, MCP-over-LAN, foreground services, SAF import.
