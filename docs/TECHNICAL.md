# Zeruel — Technical Reference

Everything about how Zeruel is built and why. If you read this top-to-bottom you'll understand the
whole system: what each module does, how a request flows end-to-end, how every subsystem works, the
data model, dependency injection, the build, security, and the known limits.

---

## 1. What Zeruel is

A **fully on-device Android personal assistant**. It listens, reasons, plans, and drives your real
apps (WhatsApp, etc.) via accessibility — with **zero cloud, zero account, zero telemetry**. Every
action is recorded in a tamper-evident, hash-chained **trust ledger**, and the phone also exposes
itself as an **MCP server** so a laptop agent (Claude Code) can drive it over the LAN.

**Six jobs:** Listen · Reason · Plan · Execute · Remember · Expose.

**Hard constraints (non-negotiable design rules):**
- Native **Kotlin + Jetpack Compose** (Material 3, dark-first).
- **Strictly on-device.** If a capability can't run locally it *degrades or disables* — it never
  phones home. There is no cloud fallback anywhere.
- On-device LLM = **AICore / Gemini Nano** with a deterministic **heuristic planner** fallback.
- Voice = **Vosk**. Embeddings = **ONNX Runtime + MiniLM-L6-v2 (384-d)**.
- `minSdk 34`, `targetSdk/compileSdk 35`. Target device: **Galaxy S23** (Snapdragon 8 Gen 2),
  packaged **arm64-v8a only**.
- Namespace `dev.sathwiky.zeruel`. Sideload-only (broad accessibility apps are rejected by Play).

---

## 2. Repository & module map

Gradle multi-module (Kotlin DSL) with a version catalog (`gradle/libs.versions.toml`) and custom
**convention plugins** in `build-logic/` (ids `zeruel.android.application`, `zeruel.android.library`,
`zeruel.android.compose`, `zeruel.kotlin.library`, `zeruel.hilt`).

| Module | Type | Responsibility |
|---|---|---|
| `:core:model` | pure JVM | Domain types: `Plan`, `ActionStep`, `ActionResult`, `LedgerEntry`/`ExecutionStep`, `SkillRecord`, `MemoryEntry`, `LearnerSuggestion`, enums (`TriggerType`, `Tier`, `Outcome`, `TrustLevel`, `SkillSource`, `MemorySource`, `SuggestionType`), and **`trust/TrustGate` + `trust/SkillTrustSource`**. |
| `:core:common` | pure JVM | `Sha256`, `LedgerHashing` (+`GENESIS_HASH`), `ZeruelJson`, `ZeruelClock`(+`FixedZeruelClock`), `DispatcherProvider`, `AtlasResult`-style sealed result, **`io/ModelArchive`** (unzip-flatten). |
| `:core:designsystem` | Android | `ZeruelTheme` (M3, dark, dynamic color), colors, typography. |
| `:core:data` | Android | Room **`ZeruelDatabase`** (7 entities, v2, **SQLCipher** + Keystore key), DAOs, repositories: `LedgerRepository` (hash chain), `InteractionRepository`, `McpClientRepository`, **`SkillRepository`** (trust read/write/seed), mappers. |
| `:feature:reasoning` | Android | `LlmEngine` iface + `AiCoreLlmEngine` (Gemini Nano) + `FakeLlmEngine`; `HeuristicPlanner`; `PlanParser` (LLM JSON→`Plan`, catalog-validated); `PromptBuilder`; `Planner` (→ `PlanOutcome`); `catalog/SkillInfo`+`ActionInfo` (decouples reasoning from actions). |
| `:feature:actions` | Android | Three-tier **`ActionLadder`**; `AccessibilityController` iface + **`ZeruelAccessibilityService`** (device) + `FakeAccessibilityController`; `AppDriver`/`DriverRegistry`; YAML driver parser+executor (snakeyaml); `WhatsAppDriver`; `SecureSurfaceGuard`; `NodeMapper`; T1 `AppFunctionsAdapter`/T3 `VisionAdapter` (dormant). |
| `:feature:voice` | Android | `HotwordDetector`/`SttEngine` ifaces + Vosk impls; **`VoicePipeline`** (state machine, emits `transcripts: SharedFlow<String>`); `VoiceService` (mic foreground service); `VoskModelProvider`. |
| `:feature:memory` | Android | `MemorySourceReader`+`SmsReader`; `Embedder`+**`OnnxMiniLmEmbedder`** + `WordPieceTokenizer`; `EmbeddingMath`/`Quantizer` (INT8); `VectorRanker`+`KeywordScorer`+**`MemorySearchEngine`** (hybrid); `RetentionPolicy`; `MemoryStore`; `MemoryIndexer`; `MiniLmModelProvider`. |
| `:feature:mcp` | Android | JSON-RPC 2.0: `McpCodec`/`McpMessages`; **`McpDispatcher`**; 5 `McpTool`s; `ApiKeyAuthenticator`; **`KtorMcpServer`** (Ktor CIO, :8765) + **`McpService`** (foreground); **`tool/Ports.kt`** (cross-feature interfaces, impl'd by `:app`). |
| `:feature:learner` | Android | `SuggestionEngine` (3 loops over the ledger); `MacroRecorder`; `LearnerRepository`; `market/LocalSkillCatalog`+`SkillManifestSource`. |
| `:feature:assistant` | Android | **Composition root.** `AssistantEngine` iface + **`ZeruelOrchestrator`**; the 5 Compose screens + `ZeruelApp` nav + `@HiltViewModel`s; cross-feature **ports** (`SpeechInput`, `ModelProvisioning`, `ServiceController`). The ONE module allowed to depend on other features. |
| `:app` | Android | `ZeruelApplication`, `MainActivity`; wires everything; **port adapters** (`AppSkillTrustSource`, `AppSpeechInput`, `AndroidSpeaker`, `AppModelProvisioning`, `AppServiceController`, MCP `Adapters.kt`); `VoiceAssistantBridge`; `BundledModelInstaller`; `SkillSeeder`; bundled model assets. |

**Dependency rule:** features → core, **never** core → feature, **never** feature → feature — with
the single exception that **`:feature:assistant`** (composition root) may compose the domain features.
Anything else that needs to cross modules uses the **ports/adapters** pattern: an interface in
`:feature:*` or `:core:model`, implemented by an adapter in `:app`.

---

## 3. End-to-end request flow

```
input (text / voice / MCP)
  → ZeruelOrchestrator.handle(input, trigger)            (confirmation uses .confirm(plan, trigger))
      → build skill catalog from DriverRegistry.all()  (SkillInfo list)
      → memory snippets (MemorySearchEngine, injected lambda)
      → Planner.plan(input, catalog, snippets)
            → AiCoreLlmEngine (Gemini Nano) → PlanParser → Plan
            → falls back to HeuristicPlanner if the model is unavailable/low-confidence
            → or PlanOutcome.NeedsClarification (asks a question)
      → TRUST GATE per step: TrustGate.evaluate(skillTrustLevel, trigger, confirmed)
            → DENY        → reply "needs AUTO_REMOTE", execute nothing, ledger REQUIRES_MANUAL
            → NEEDS_CONFIRM → reply "About to: …; confirm", execute nothing, ledger REQUIRES_MANUAL
            → ALLOW       → ActionLadder.execute(step) for each step
      → LedgerRepository.append(trigger, steps, outcome)   (hash-chained)
      → AssistantReply(message, outcome)  → UI text and/or TextToSpeech
```

The orchestrator is `ZeruelOrchestrator` in `:feature:assistant`, provided as a singleton. Voice and
MCP reach it through `:app` (see §4.1, §4.7) — the feature modules stay decoupled.

---

## 4. Subsystems in depth

### 4.1 Voice (`:feature:voice` + `:app` bridge)
- `VoicePipeline` is a state machine (idle → listen-for-hotword → transcribe → emit → repeat) built
  from a `HotwordDetector` + `SttEngine`. It exposes **`transcripts: SharedFlow<String>`**.
- `VoiceService` is a microphone **foreground service** (`FOREGROUND_SERVICE_TYPE_MICROPHONE`) that
  runs `pipeline.run()`. Vosk impls: `VoskHotwordDetector` (grammar `"hey zeruel"`) + `VoskSttEngine`
  (AudioRecord @16 kHz). `VoskModelProvider` loads the model from `filesDir/vosk-model`.
- **The bridge** lives in `:app`: `VoiceAssistantBridge` collects `pipeline.transcripts`, calls
  `AssistantEngine.handle(t, TriggerType.VOICE)`, and speaks the reply via **`AndroidSpeaker`**
  (Android `TextToSpeech`). Started from `ZeruelApplication` on an app-lifetime coroutine scope.
- **Tap-to-talk** (the reliable demo path): a `SpeechInput` port (impl `AppSpeechInput` over
  `VoskSttEngine`) is injected into the chat VM; the mic button captures one utterance → `send()`.
  *Why:* Vosk's small lexicon won't reliably spot the coined word "Zeruel", so button-triggered STT
  is dependable while the always-on hotword stays available.

### 4.2 Reasoning (`:feature:reasoning`)
- `LlmEngine` abstraction with `AiCoreLlmEngine` (real Gemini Nano via `com.google.ai.edge.aicore`)
  and `FakeLlmEngine` (tests). `Planner` orchestrates: prompt → engine → `PlanParser` (LLM JSON →
  catalog-validated `Plan`, strips code fences) → if unavailable/invalid, **`HeuristicPlanner`**
  (deterministic keyword/intent matching) → else `NeedsClarification`.
- Reasoning never depends on `:feature:actions`. The action surface is passed in as
  `List<SkillInfo>` (each `SkillInfo` has `ActionInfo`s with param names), derived by the
  orchestrator from `DriverRegistry`.

### 4.3 Action ladder (`:feature:actions`)
- `ActionLadder.execute(step)` tries **Tier 1 → Tier 2 → Tier 3**:
  - **T1 AppFunctions** (`AppFunctionsAdapter`) — dormant/feature-detected.
  - **T2 Accessibility** — the live workhorse: resolves the `AppDriver` from `DriverRegistry`,
    grabs the live `AccessibilityController`, runs the driver's action sequence.
  - **T3 Vision** (`VisionAdapter`) — dormant; only attempted if T2 fails and it's available.
- `AccessibilityController` is the interface every driver uses (launchApp, find/waitForNode, click,
  setText, scroll, globalAction, tap, currentPackage, isSecureSurface, **snapshotText**). On device
  it's `ZeruelAccessibilityService` (a static `instance` holder so the ladder can reach it);
  `FakeAccessibilityController` backs the unit tests. `NodeMapper` converts Android nodes → `UiNode`.
- `AppDriver` = per-app skill (`skill`, `packageName`, `displayName`, `supportedActions`, `execute`).
  `WhatsAppDriver` ships first; new apps can be **YAML drivers** (declarative selectors + steps,
  parsed by snakeyaml). `SecureSurfaceGuard` refuses to act on protected surfaces (payment/biometric
  are never bypassed).

### 4.4 Trust ladder (`:core:model` + `:core:data` + enforcement)
- Per-skill **`TrustLevel`**: `ASK_EVERY_TIME` (default) < `AUTO_NOTIFY` < `AUTO_SILENT` < `AUTO_REMOTE`.
- **`TrustGate.evaluate(level, trigger, confirmed)`** (pure, in `:core:model`):
  - `trigger == MCP` → ALLOW only if `AUTO_REMOTE`, else **DENY** (remote execution needs the top rung).
  - local triggers → `ASK_EVERY_TIME` → ALLOW if `confirmed` else **NEEDS_CONFIRMATION**; any auto-* → ALLOW.
- **`SkillTrustSource`** resolves a skill's level; `AppSkillTrustSource` maps planner skill name →
  driver package → `SkillRepository.trustLevelForPackage()` (default ASK_EVERY_TIME). `SkillSeeder`
  registers built-in drivers in the skills table at startup so they appear in Settings.
- Enforced in **two places**: `ZeruelOrchestrator` (text/voice — produces the confirm/deny replies)
  and the MCP `ExecuteSkillAdapter` (remote — requires AUTO_REMOTE). The chat UI surfaces a
  **Confirm & run / Cancel** affordance; Settings → *Skills & trust* lets you raise/lower a level.

### 4.5 Trust ledger (`:core:data`)
- `LedgerRepository.append(...)` writes a `LedgerEntry` whose `entryHash = SHA-256(canonicalData ||
  prevHash)`. The first entry chains on `GENESIS_HASH`. Editing any past entry invalidates every
  subsequent hash. `verifyChain()` walks the chain and returns `Valid` or `Broken(atIndex, reason)`.
- Stored in the `audit_chain` table; the DB is **SQLCipher-encrypted** with a **Keystore-managed key**
  (`DatabaseKeyProvider`; `InMemoryDatabaseKeyProvider` fake for tests). Surfaced in the Activity tab
  with a **Verify chain** button. Gated (un-executed) attempts are ledgered as `REQUIRES_MANUAL`.

### 4.6 Memory (`:feature:memory`)
- Readers implement `MemorySourceReader`; `SmsReader` reads `content://sms` (degrades to empty
  without READ_SMS). `MemoryIndexer` reads each source, embeds `"subject content"`, INT8-quantizes
  the vector, and upserts to `MemoryStore` with a per-source retention expiry (`RetentionPolicy`).
- Embeddings: `OnnxMiniLmEmbedder` (ONNX Runtime + MiniLM-L6-v2, inputs `input_ids`/`attention_mask`/
  `token_type_ids` → `last_hidden_state`, mean-pooled + L2-normalized) with a pure-Kotlin
  `WordPieceTokenizer`. Degrades to `null` (→ keyword-only) if the model is absent.
- Search: **`MemorySearchEngine`** fuses cosine **`VectorRanker`** (over the INT8 BLOB) with
  term-coverage **`KeywordScorer`** (α≈0.6) and dedups. A Room **`@Fts4`** external-content table
  (`memory_fts`) provides real SQLite full-text search under SQLCipher (Room has no FTS5 binding —
  documented substitution). "Forget X" deletes by source.

### 4.7 MCP server (`:feature:mcp` + `:app` adapters)
- JSON-RPC 2.0 over **Ktor CIO** on **:8765** (`POST /rpc`, `GET /sse`), `X-API-Key` header.
  `McpDispatcher` handles `initialize`/`ping`/`tools/list`/`tools/call`; unknown → `-32601`.
- Five tools: `query_memory`, `list_skills`, `recent_activity`, `read_screen`, `execute_skill`.
  `ApiKeyAuthenticator` hashes the key (`Sha256`) and matches `mcp_clients.apiKeyHash`, touching
  `lastUsed`. **Every tools/call is ledgered** (`TriggerType.MCP`).
- **Decoupling via ports** (`tool/Ports.kt`): tools depend on interfaces (`MemoryQueryPort`,
  `SkillCatalogPort`, `ActivityPort`, `ScreenReaderPort`, `SkillExecutionPort`, `McpAuditPort`); the
  real adapters live in `:app/mcp/Adapters.kt`. `ExecuteSkillAdapter` runs the action ladder **under
  the trust gate** (MCP ⇒ AUTO_REMOTE required); `ScreenReaderAdapter` returns
  `ZeruelAccessibilityService.snapshotText()`. `McpService` (foreground, `specialUse` type) hosts the
  server; a Settings toggle starts/stops it; clients are registered (one-time key reveal) via
  `McpClientRepository`.

### 4.8 Learner (`:feature:learner`)
- `SuggestionEngine.analyze(history)` mines the ledger for 3 suggestion types: `SELECTOR_UPDATE`
  (repeated fails), `TRUST_PROMOTION` (repeated success), `INTENT_PATTERN` (repeated intents).
  `LearnerRepository` persists/streams pending suggestions; Settings → *Improve* runs the analysis
  and accept/dismisses. `MacroRecorder` (record `ActionStep`s → `Macro`) and
  `LocalSkillCatalog`/`SkillManifestSource` (on-device skill install) exist and are unit-tested; their
  Settings UI is the one **deferred** surface (see §10).

### 4.9 UI (`:feature:assistant`)
- Jetpack Compose, Material 3, dark-first. `ZeruelApp` = bottom-nav scaffold over five screens:
  **Home** (status: skills, ledger count, model/memory readiness), **Chat** (text + tap-to-talk +
  confirm/cancel), **Memory** (search), **Activity** (ledger + verify), **Settings** (Models,
  Services & access, MCP clients, Skills & trust, Improve, forget-SMS, Privacy). Each screen has a
  `@HiltViewModel`. `MainActivity` requests runtime permissions and hosts `ZeruelApp()`.

---

## 5. Data model (Room, DB v2, SQLCipher)

Seven entities / tables: `interactions`, `executions`, `skills` (incl. `trustLevel`, `source`,
`healthScore`, `manifestJson`), `memory_entries` (incl. INT8 `embedding` BLOB, `retentionExpiresAt`)
+ the `memory_fts` FTS4 shadow table, `audit_chain` (`prevHash`, `entryHash`, `entryData`),
`mcp_clients` (`apiKeyHash`, `lastUsedAt`), `learner_suggestions`. The DB key is Keystore-managed;
pre-release uses `fallbackToDestructiveMigration`.

---

## 6. Dependency injection (Hilt)

Each feature owns a Hilt module (`VoiceModule`, `ReasoningModule`, `ActionsModule`, `MemoryModule`,
`McpModule`, `LearnerModule`, `AssistantModule`, `DataModule`). `:app` provides the **adapters** for
all cross-module ports via `AppWiringModule` (@Binds: `SkillTrustSource`, `Speaker`, `SpeechInput`,
`ModelProvisioning`, `ServiceController`), `AppVoiceModule` (app `CoroutineScope` + `VoiceAssistantBridge`),
and `AppMcpModule` (@Binds the six MCP ports → `Adapters.kt`).

> **DI gotcha (hit twice):** injecting a previously-unreached `@Provides` (e.g. `MemoryIndexer`,
> `KtorMcpServer`) makes its `List<X>` dependency reachable, and Kotlin's covariant wildcard
> (`List<? extends X>`) then mismatches the provider. Fix: `List<@JvmSuppressWildcards X>` on the
> `@Provides` parameter.

---

## 7. Model provisioning (bundled)

Both models ship **inside the APK** under `app/src/main/assets/models/`:
- `vosk-model.zip` — `vosk-model-small-en-us-0.15` (~40 MB).
- `minilm.zip` — `Xenova/all-MiniLM-L6-v2` `model_quantized.onnx` (renamed `model.onnx`) + `vocab.txt` (~15 MB).

`BundledModelInstaller` (in `:app`) unpacks them into `filesDir/{vosk-model,minilm}` on first launch
via `ModelArchive.unzipFlattened` (idempotent — skips already-installed), and auto-indexes SMS once
READ_SMS is granted (`MainActivity` also triggers an index on the permission grant).
`androidResources { noCompress += "zip" }` stores the already-compressed zips as-is. The Settings →
*Models* SAF import remains as an override (e.g. to swap in a full-precision MiniLM). APK ≈ **154 MB**,
fully self-contained.

---

## 8. Build, test, CI

- **Build loop (local):** `JAVA_HOME=jdk-21`, `./gradlew test assembleDebug` (Gradle 8.11.x, AGP
  8.7.x, Kotlin 2.0.x). On Windows **don't run `clean`** (file lock); use incremental. APK at
  `app/build/outputs/apk/debug/app-debug.apk`. arm64-v8a only (`abiFilters`).
- **Testing strategy:** every device-only capability sits behind an interface with a `Fake*` impl, so
  the logic is **unit-tested on the JVM** while the real impl is compile-verified. **144 unit tests**
  pass (116 Android-lib `testDebugUnitTest` + 28 pure-JVM in `:core:model`/`:core:common`).
  **Device-only paths** (AICore, mic/Vosk, ONNX inference, accessibility tapping, MCP-over-LAN,
  foreground services, SAF) are compile-verified here and proven on the S23.
- **CI:** `.github/workflows/ci.yml` runs tests + `lintDebug` + `assembleDebug` and uploads the APK
  artifact on every push; a `vX.Y.Z` tag publishes a GitHub Release with the APK (release-on-tag may
  need a separate tag push to fire). `.github/workflows/pages.yml` deploys `landing/` to GitHub Pages.

---

## 9. Security model

- **Sideload-only**, **open source (Apache-2.0)**. The accessibility scope ("can read every screen,
  tap anywhere") is documented prominently and required to drive apps with no API.
- **Trust ledger** hash-chained + tamper-evident; **per-action trust levels** default to
  "ask every time"; climbing is explicit.
- **SQLCipher**-encrypted DB with a **Keystore**-managed key. **No telemetry, no cloud, no account.**
- **Payment / biometric / secure surfaces are never bypassed** (`SecureSurfaceGuard`).
- **MCP server is LAN-only**, API-key-gated, and every call is ledgered; remote execution requires the
  explicit `AUTO_REMOTE` trust rung.

---

## 10. Known limits & deferred work

- **Not yet device-proven.** The 144 tests cover logic; the S23 is the proof for the real device
  paths. Runbook: `docs/demo-script.md`; quick guide: `docs/TESTING.md`.
- **MiniLM is INT8-quantized** (for APK size). If on-device semantic ranking is weak, swap the
  bundled `minilm.zip` for the full-precision `model.onnx` (~90 MB) and re-release. The embedder
  fails *safe* — on any ONNX error it returns null and memory degrades to keyword/FTS search.
- **Wake word.** Vosk's small lexicon won't reliably spot "Zeruel"; tap-to-talk is the dependable path
  until a custom acoustic model is provisioned.
- **Action ladder Tier 1 (AppFunctions) and Tier 3 (Vision) are dormant** (feature-detected); Tier 2
  (Accessibility) is the live workhorse.
- **Deferred UI:** the **macro-recorder** and **marketplace-install** Settings surfaces. Both engines
  exist and are unit-tested; only the Settings screens are missing (skipped to avoid hollow buttons).
- **AppFunctions cross-app calling** requires Google's Early Access approval; built behind an adapter,
  demo-gated.

---

## 11. Distribution

- **Repo:** https://github.com/sathwik-y/Zeruel (branch `main`, sole author `sathwik-y`).
- **Release:** [v0.1.1](https://github.com/sathwik-y/Zeruel/releases/latest) — self-contained
  `app-debug.apk` (~154 MB).
- **Landing:** https://zeruel.sathwiky.dev (GitHub Pages, HTTPS) — also `sathwik-y.github.io/Zeruel`.
- **Namespace:** `dev.sathwiky.zeruel`. Historical design docs live in `docs/superpowers/` and the
  original product spec is `atlas-android-assistant-spec.md` ("Atlas" was the pre-rename codename).
