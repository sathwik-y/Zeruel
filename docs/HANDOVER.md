# Zeruel — Agent Handover (finish the build)

You are taking over **Zeruel**, a fully on-device Android personal assistant. **All 9 phases of the
spec are coded, the project compiles, and 102 JVM unit tests pass** — but it is a **scaffold that
compiles, not a verified working app**. Your job: **finish the wiring so it runs end-to-end, make it
sideloadable + testable on a Galaxy S23, tweak the landing page, and give the project a real name**
(the current "Zeruel" is a placeholder).

## 0. Read these first (authoritative, in order)
1. This file.
2. `atlas-android-assistant-spec.md` — the product spec (what Zeruel is).
3. `docs/superpowers/specs/2026-06-25-atlas-android-assistant-design.md` — resolved decisions; overrides the spec.
4. `docs/superpowers/plans/2026-06-26-phase-{5..9}-*.md` — the per-phase plans already executed (templates for new work).
5. Your recalled memory: **`atlas-finish-tasks`** (the actionable checklist), plus `atlas-project`, `atlas-architecture`, `atlas-build-env`, `atlas-commit-style`.

## 1. Who the user is / how to work
- User: **Sathwik** — strong full-stack engineer, new to Android. He **delegates all technical decisions to you**; only ask **feature/experience** questions (multiple-choice). Otherwise build autonomously and checkpoint briefly.
- **Commits:** maximum number of small atomic commits, conventional prefixes (`feat:`/`fix:`/`build:`/`docs:`/`test:`), **NO AI/Claude signature**. Work on a `topic-<name>` branch, then `git merge --no-ff` to `main`.
- **Methodology (superpowers):** `writing-plans` → `executing-plans` (TDD: failing test → impl → green → commit) → `finishing-a-development-branch`. Device-only code behind interfaces with `Fake*` impls, unit-tested on the JVM.

## 2. Locked constraints (do not relitigate)
- Native **Kotlin + Jetpack Compose**, Gradle multi-module + convention plugins (`build-logic`). Hilt, Room, Coroutines. Namespace `dev.sathwiky.zeruel.*` (**will change with the rename — see §5**).
- **Strictly on-device. ZERO cloud, zero account, no telemetry.** A capability that can't run locally degrades/disables.
- On-device LLM = AICore/Gemini Nano + deterministic heuristic fallback. Voice = Vosk. Embeddings = ONNX MiniLM. `minSdk 34`, `targetSdk/compileSdk 35`. Target device **Galaxy S23**.

## 3. Build & verify — THE key advantage
A real Android SDK is installed locally; compile + unit-test for real (never write code blind):
```
$env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat test assembleDebug --console=plain
```
- **Don't run `clean`** (Windows file-lock); use incremental. Confirm new tests actually ran via `build/test-results/**/*.xml`, not just "BUILD SUCCESSFUL".
- There is **no emulator or device here** — on-device behavior (AICore, mic/Vosk, ONNX, accessibility tapping, MCP-over-LAN) is **compile-verified only**. Final proof is on the S23; `docs/demo-script.md` is the runbook.

## 4. Exact status (2026-06-26)
- **Phases 0–9 merged to `main`.** 102 unit tests pass; `test assembleDebug` green; debug APK ≈ 99 MB (arm64-v8a). Modules: `:core:{model,common,designsystem,data}`, `:feature:{actions,reasoning,voice,memory,mcp,assistant,learner}`, `:app`.
- **What genuinely works (logic tested + wired):** text chat → planner → action ladder → trust ledger → reply (Chat tab is wired to `ZeruelOrchestrator`); the 5-screen Compose UI; memory hybrid-search ranking; hash-chained ledger + verify; MCP JSON-RPC protocol/auth/dispatch; learner/macro/marketplace logic.
- See `atlas-finish-tasks` memory for the full module/decision map.

## 5. YOUR MANDATE — make it actually end-to-end (the gaps, verified)
Each is mostly **integration, not invention**. Do them TDD where there's logic; provide on-device smoke steps.
1. **Voice → orchestrator** — `VoiceService` runs the pipeline but ignores `VoicePipeline.transcripts`. Collect them → `AssistantEngine.handle(t, TriggerType.VOICE)` → reply via on-device `TextToSpeech` and/or notification. Recommended: an **`:app` coordinator** (started from `ZeruelApplication`) injecting the singleton `VoicePipeline` + `AssistantEngine` — keeps the "only `:feature:assistant` crosses to features" rule.
2. **Start the MCP server** — `KtorMcpServer` is built/injected but nothing calls `.start()`. Add a foreground service (mirror `VoiceService`) + a Settings toggle + manifest entry.
3. **De-stub `execute_skill`** — `app/.../app/mcp/Adapters.kt::ExecuteSkillAdapter` returns "requires_manual". Inject `ActionLadder` and actually execute; keep ledgering.
4. **De-stub `read_screen`** — add a screen-snapshot method to `AccessibilityController` (impl in `ZeruelAccessibilityService` via `NodeMapper`); `ScreenReaderAdapter` calls it.
5. **Enforce the trust ladder** — `TrustLevel`/ASK_EVERY_TIME is stored but never checked before executing. Gate execution on it (the spec's core safety promise — currently unfulfilled).
6. **Surface learner / macro / marketplace** — they have engines but no UI and aren't invoked. Wire into Settings; add a real `SkillManifestSource` (bundled assets); run the learner over the ledger.
7. **Model provisioning UX** — voice + memory do nothing without the Vosk + MiniLM models on-device. Add a first-run import (SAF picker) or bundle MiniLM (~23 MB) in assets. **This is a hard blocker for "ready to test".**
8. *(Optional for the demo)* additional memory readers (WhatsApp/Gmail/…) behind `MemorySourceReader`.

## 6. The two product asks
- **Rename the project** ("Zeruel" is a placeholder). Run a short naming exercise WITH Sathwik. Decide scope: display-name + landing only (cheap) vs full `dev.sathwiky.zeruel` namespace refactor (every file + Hilt + Room + manifests + `applicationId` — one big mechanical commit). Theme: on-device / private / trust. Starter shortlist: Aegis, Bastion, Warden, Keep, Lokal, Onyx, Tether, Sentinel (check Play-store/trademark collisions). Update README + `landing/` when it lands.
- **Tweak the landing page** (`landing/index.html`/`styles.css`/`app.js`) — Sathwik wants changes; **ask what** (it's a feature/experience decision). Current design: "device-at-night" deep blue-slate + warm amber, Space Grotesk + IBM Plex, signature = animated hash-chain ledger.

## 7. Owner items (not code — Sathwik / accounts)
- **Git author:** every commit is authored `sathwik-y <sathwik.yellapragada@gmail.com>`. No AI/Claude signature in any commit message.
- **CI / APK delivery:** `.github/workflows/ci.yml` runs tests + lint + `assembleDebug` on every push and uploads the debug APK; pushing a `vX.Y.Z` tag publishes a GitHub Release with the sideload APK.

## 8. First actions
1. Read §0 docs + the memories (esp. `atlas-finish-tasks`).
2. Run `test assembleDebug` once to confirm green on your machine.
3. Ask Sathwik the two feature questions (landing changes; rename shortlist + how deep). Then `writing-plans` for a "Phase 10 — wire it up + provisioning" pass and go, gap by gap.
