# Atlas — Build Design & Decisions

> **Companion to:** `atlas-android-assistant-spec.md` (the product spec).
> This document records the **resolved engineering decisions**, the **module architecture**,
> the **build sequencing**, and the **verification strategy**. Where this doc and the spec
> disagree, **this doc wins** (it reflects decisions made after the spec was written).
> **Date:** 2026-06-25 · **Builder:** Sathwik Yellapragada

---

## 1. Decisions locked (and deltas from the spec)

| # | Decision | Choice | Rationale / delta from spec |
|---|---|---|---|
| D1 | **Platform/framework** | Native **Kotlin + Jetpack Compose**, single Android app | Every core capability is a native-only API (AccessibilityService, AICore, AppFunctions, MediaProjection, foreground mic service, ContentResolver, Keystore). Cross-platform frameworks cannot reach these. |
| D2 | **Cloud usage** | **None. Strictly on-device.** | **Delta:** the spec's §5.2 cloud fallback, §9 cloud cost, and "opt-in Claude API" are **removed**. If a capability cannot run locally it degrades or disables; it never sends data off-device. |
| D3 | **On-device LLM** | **AICore / Gemini Nano first**, with a **bundled local-model fallback** (MediaPipe LLM Inference, small quantized model) when AICore/Nano is unavailable | Strict-local means we cannot assume AICore exists on every device (incl. the target Galaxy S23). The `LlmEngine` interface has three impls: `AiCoreLlmEngine`, `BundledLlmEngine`, `FakeLlmEngine` (tests). |
| D4 | **Build sequencing** | **Subsystem-complete, dependency-ordered**; app stays installable at every stage | Each subsystem is built to full depth and integrated before the next. The scaffold runs from day one; every milestone yields an installable APK that does progressively more. |
| D5 | **V1 driver set** | WhatsApp (first), Gmail, Swiggy, Rapido, PhonePe, Calendar, Notes | Confirmed. WhatsApp `send_message` is the first/safest demo driver. PhonePe never bypasses biometric. |
| D6 | **Distribution** | Sideload-only; **APKs built by CI (GitHub Actions) on every push**, downloaded from Actions/Releases | The build sandbox has no Android SDK, so APKs are produced in CI, not locally. Delivery wiring deferred per user ("decide later"). |
| D7 | **Target device** | Galaxy **S23** (Snapdragon 8 Gen 2, 8 GB) primary; `minSdk 34`, `targetSdk 35`, `compileSdk 35` | S23 is the real test bench. `minSdk 34` (Android 14) matches the spec's floor and the `FOREGROUND_SERVICE_MICROPHONE` + granular foreground-service-type requirements without compat branches; AppFunctions (Android 16+) and AICore paths feature-detect at runtime. |
| D8 | **Commits** | Many small atomic commits; **no AI/Claude signature** in messages | Per builder preference. Conventional-commit prefixes (`feat:`, `chore:`, `test:`…). |

### Spec sections explicitly cut or amended
- **Cut:** cloud LLM fallback (§5.2 cloud), Claude API key storage path, cloud cost model (§9 cloud), Tailscale-as-cloud framing (Tailscale stays as an *optional local-network* convenience only, no third-party relay assumed in V1).
- **Amended:** "Gemini Nano 4 via AICore" → "AICore/Nano **or** bundled local model, runtime-selected" (D3).
- **Kept as written:** action ladder (3 tiers), trust ledger + hash chain, memory layer, MCP server (LAN only in V1), per-app drivers, macro recorder, marketplace, learner.

---

## 2. Module architecture (Gradle multi-module)

Gradle (Kotlin DSL) with version catalog (`gradle/libs.versions.toml`). Hilt for DI. Coroutines/Flow for async.

```
:app                     Application, Hilt graph, MainActivity, Compose nav host, service registration
:core:model              Pure-Kotlin domain types (Plan, ActionStep, ActionResult, TrustLevel…)   [JVM, unit-tested]
:core:common             Result types, dispatchers, crypto (sha256/argon2), clock abstraction       [JVM, unit-tested]
:core:designsystem       Material 3 theme, color, typography, reusable Compose components
:core:data               Room DB + entities + DAOs + repositories + Keystore-backed encryption
:feature:ledger          Hash-chained trust ledger (logic [JVM-tested] + Compose Activity screen)
:feature:actions         Action ladder, AtlasAccessibilityService, AppDriver SDK, YAML driver parser [parser JVM-tested]
:drivers                 Built-in app drivers (WhatsApp, Gmail, Swiggy, Rapido, PhonePe, Calendar, Notes)
:feature:reasoning       Intent parser + Planner; LlmEngine abstraction (AiCore / Bundled / Fake)    [plan schema JVM-tested]
:feature:voice           Hotword + STT foreground service, abstractions + fakes
:feature:memory          Source readers → embeddings → SQLite (vector + FTS5) → query engine         [math/dedup JVM-tested]
:feature:mcp             Ktor HTTP+SSE server, MCP tool surface, API-key auth                        [protocol JVM-tested]
:feature:home            Home dashboard screen
:feature:conversation    Chat-style interaction screen
:feature:skills          Skill manager + marketplace browse
:feature:settings        Permissions, hotword, retention, MCP config, trust ladder
```

**Dependency direction:** features → core; never core → feature. `:core:model` and `:core:common` are pure Kotlin/JVM (no Android SDK) so they unit-test without a device. Each device-bound capability sits behind an interface in a feature module with a `Fake*` implementation, so the app compiles and runs even where the underlying API is absent.

**Why multi-module:** parallel build/test, enforced boundaries (a driver can't reach into the ledger's internals), and it matches how the spec already decomposes the system. It is also how I keep files small and focused.

---

## 3. Build phases (each = its own plan + commits)

| Phase | Deliverable | Verifiable in sandbox? |
|---|---|---|
| **P0 — Foundation** | Gradle multi-module scaffold, version catalog, Hilt, Compose app shell + nav, design system, CI workflow (build + JVM tests), README skeleton | Config correctness only (no SDK). CI proves the real build. |
| **P1 — Data + Trust Ledger** | Room schema (all tables from spec §6), repositories, Keystore encryption, **hash-chained ledger** + verification, Activity screen | **Yes** — ledger/crypto/schema logic is JVM-unit-tested. |
| **P2 — Action Ladder + Accessibility** | `AtlasAccessibilityService`, node-tree query/gesture primitives, `AppDriver` SDK, **YAML driver parser**, WhatsApp driver, secure-surface guard | Parser + planner-of-steps JVM-tested; on-device behavior tested by you on S23. |
| **P3 — Reasoning** | `LlmEngine` (AiCore/Bundled/Fake), intent parser, planner, JSON plan schema + validation, memory-snippet enrichment hook | Plan schema/validation JVM-tested; Fake engine drives integration. |
| **P4 — Voice** | Hotword (Porcupine) + STT (Cheetah/Whisper) foreground service, lifecycle/battery heuristics, graceful degradation | Service wiring; mic behavior tested on S23. |
| **P5 — Memory** | Source readers (SMS first), embedding model (ONNX MiniLM), on-device vector + FTS5 search, retention policies, "forget" | Embedding quantization + ranking + dedup JVM-tested. |
| **P6 — MCP server** | Ktor HTTP+SSE, tools (`query_memory`, `execute_skill`, `read_screen`, `list_skills`, `recent_activity`), API-key auth, client registry | MCP protocol/codec + auth JVM-tested. |
| **P7 — Companion UI** | Home, Conversation, Memory, Skills, Activity, Settings — full Compose surfaces wired to real data | Compose previews; interaction tested on device. |
| **P8 — Advanced** | Learner (3 loops), Macro recorder, Marketplace client, Tier-1 AppFunctions adapter, Tier-3 Vision adapter | Logic JVM-tested; device paths on S23. |
| **P9 — Landing page** | Static marketing/landing site + README polish + demo script | Yes — plain web, fully buildable/preview here. |

The app is launchable from P0 and gains a working subsystem each phase.

---

## 4. Verification strategy (the honest constraint)

The build sandbox has **JDK 21 + git only** — no Android SDK, Gradle, emulator, or device. Therefore:

1. **What I verify here:** all pure-JVM logic (`:core:model`, `:core:common`, ledger hash chain, YAML parser, plan schema, MCP protocol, embedding math, dedup/ranking) via **JUnit tests** run by Gradle in CI, and locally if the wrapper can fetch dependencies.
2. **What CI verifies:** the *real* Android compile + lint + unit tests + assembleDebug, on every push (GitHub Actions has the SDK). This is the source of truth for "does it build."
3. **What only you can verify (S23):** accessibility automation, mic/hotword, AICore/Nano, MediaProjection capture, real per-app drivers, MCP-over-LAN. I provide an on-device **smoke-test checklist** per phase.
4. **Correct-by-construction discipline:** strong typing, sealed result types, interface+fake for every device API, no `!!`, explicit error modes — so the parts I can't run are as defensible as the parts I can.

---

## 5. Security posture (unchanged from spec §10, reinforced)

- Sideload-only; broad accessibility documented prominently in README.
- Trust ledger hash-chained + tamper-evident; per-action trust levels start at "ask every time."
- Memory DB + API keys encrypted with Android Keystore-managed keys.
- Payment/biometric/secure surfaces never bypassed.
- No telemetry, no cloud, no remote update without user pull.
- MCP server is **LAN-only**, API-key-gated, every call ledgered.

---

## 6. Out of scope for V1 (from spec §15, plus)

iOS; continuous screen recording; federated learning; banking deep-integration beyond read-only; replacing the default assistant; cross-device memory sync; smart-home; game automation. **Added:** no cloud anything (D2); AppFunctions cross-app calling is built behind an adapter but demo-gated on EAP availability.

---

## 7. Definition of done (per spec §14)

A sideloaded APK on the S23 that, fully offline: wakes on "Hey Atlas", transcribes, plans on-device, drives WhatsApp (and the other V1 apps) via the action ladder, records every action in the trust ledger, answers memory queries over personal data, and exposes itself as an MCP server to Claude Code on the same LAN — plus a landing page that tells the story.
