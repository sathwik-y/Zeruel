# Atlas — Agent Handover

You are continuing the build of **Atlas**, a fully on-device Android personal assistant, from a detailed spec. The previous agent built Phases 0–4. Pick up at **Phase 5**.

## 0. Read these first (authoritative, in order)
1. `atlas-android-assistant-spec.md` — the product spec (what Atlas is).
2. `docs/superpowers/specs/2026-06-25-atlas-android-assistant-design.md` — **resolved engineering decisions; overrides the spec where they differ.**
3. `docs/superpowers/plans/2026-06-25-phase-*.md` — the per-phase implementation plans (0–4 done; use them as the template for new phases).
4. This file.

## 1. Who the user is / how they want you to work
- User: **Sathwik** — strong full-stack engineer, new to Android. He **delegates all major technical decisions to you**; only ask him **feature/experience** questions (use a multiple-choice question tool when you do).
- **Pacing:** "keep building, phase by phase" — work autonomously through phases, merge each to `main`, and give a short checkpoint at each phase boundary. Don't stop to ask permission for technical choices.
- **Commits (hard rules):** NO AI/Claude signature in commit messages. Make the **maximum number of small atomic commits** (conventional prefixes `feat:`/`build:`/`ci:`/`docs:`/`test:`). One logical change per commit.
- **Methodology (superpowers skills):** for each phase — `writing-plans` (write `docs/superpowers/plans/…`, commit it) → work on a **`phase-N-<name>` branch** → `executing-plans` (TDD: failing test → impl → green → commit) → `finishing-a-development-branch` (verify, then `git merge --no-ff` to `main`, delete branch). Use `Fake*` impls for device-only code so logic is JVM-unit-tested.

## 2. Locked decisions / constraints (do not relitigate)
- **Native Kotlin + Jetpack Compose**, Gradle multi-module + convention plugins (`build-logic`). Hilt, Room, Coroutines. Namespace `dev.sathwik.atlas.*`.
- **Strictly on-device. ZERO cloud, zero account.** If something can't run locally, the feature degrades/disables — it never phones home. (No cloud LLM fallback exists; don't add one.)
- On-device LLM = **AICore/Gemini Nano** primary (`AiCoreLlmEngine`) + deterministic **heuristic fallback**. No bundled model.
- Voice = **Vosk** (open, no key), behind `HotwordDetector`/`SttEngine`.
- `minSdk 34`, `targetSdk 35`, `compileSdk 35`. Target device **Galaxy S23** (Snapdragon 8 Gen 2).
- V1 driver set: WhatsApp (done), then Gmail, Swiggy, Rapido, PhonePe, Calendar, Notes.

## 3. Build & verify — THIS IS THE KEY ADVANTAGE
A full Android SDK is installed locally, so you can **compile and unit-test for real in-sandbox** (don't write code blind):
- SDK at `C:\Users\sathw\AppData\Local\Android\Sdk`; `local.properties` already points to it (gitignored).
- Use the **PowerShell tool** (env vars don't persist between calls, so set `JAVA_HOME` each time):
  ```
  $env:JAVA_HOME="C:\Program Files\Java\jdk-21"; Set-Location "D:\Projects\androidassistant"; .\gradlew.bat <tasks> --console=plain
  ```
- Tasks: `test` (all JVM unit tests), `:<module>:testDebugUnitTest --tests "*X*"`, `lintDebug`, `assembleDebug` → APK at `app\build\outputs\apk\debug\app-debug.apk`.
- **Gotcha:** don't run `clean` (Windows file-lock fails it); use incremental. First build downloads deps (~5 min), then config-cache is fast.
- Verify every phase with `test assembleDebug` (green) before merging. Confirm test methods actually ran (read `build/test-results/**/*.xml`), don't trust "BUILD SUCCESSFUL" alone for new tests.

## 4. Exact status (as of this handover)
- **Phases 0–4 DONE and merged to `main`.** ~55 unit tests pass, 52 commits, `test assembleDebug` green, APK ~118 MB.
  - P0 Foundation · P1 Data + hash-chained Trust Ledger (Room/SQLCipher) · P2 Action Ladder + Accessibility (AppDriver SDK, YAML drivers, WhatsApp, secure-surface guard) · P3 Reasoning (real AICore Gemini Nano + heuristic, plan parser, Planner) · P4 Voice (Vosk hotword+STT, foreground service).
- Module/pattern map + every build gotcha already solved: see the `atlas-architecture` memory.

## 5. What's next
**P5 Memory** → P6 MCP server → **P7 full Compose UI** (where it becomes visibly usable — consider doing a small top-level orchestrator + UI earlier if the user wants to *see* it run on the S23) → P8 advanced (learner, macro recorder, marketplace, Tier-1 AppFunctions, Tier-3 Vision) → P9 landing page.

**P5 Memory** (`:feature:memory`): source readers (start with **SMS** via `ContentResolver content://sms`), on-device embeddings (ONNX MiniLM-L6-v2 INT8 via ONNX Runtime Mobile), vector search (sqlite-vec if you can bundle the extension, else cosine-similarity over a BLOB column) + FTS5 keyword, per-source retention + "forget". Reuse `:core:data` (the `memory_entries` entity + `MemoryDao` already exist). Keep readers/embedder behind interfaces with fakes; unit-test ranking/dedup/quantization on the JVM.

## 6. Open TODOs / debts to fold in
- **Top-level orchestrator** not built yet: wire `VoicePipeline` transcript → `Planner.plan` (feed `List<SkillInfo>` derived from `DriverRegistry`) → `ActionLadder.execute` → `LedgerRepository.append` → spoken/visual reply. Likely an `:app` coordinator or a small `:feature:assistant`. Good to do alongside P7 UI.
- **APK slimming:** add `abiFilters("arm64-v8a")` (or ABI splits) — SQLCipher+Vosk+AICore bundle 4 ABIs; arm64-only ~halves the 118 MB for the S23.
- **Vosk model (~50 MB)** provisioning UX (download/import into `filesDir/vosk-model`); engines already degrade gracefully when absent.
- **GitHub/CI APK delivery is deferred** (user said "decide later"; `gh` installed but not authenticated). CI workflow already committed at `.github/workflows/ci.yml` — when the user wants it, have them run `! gh auth login`, then push; CI builds the APK artifact.
- Device-only paths (accessibility automation, AICore on the actual S23, mic/STT, foreground service) can only be verified by the user on the phone — provide an on-device smoke-test checklist per phase.

## 7. First actions for the next agent
1. Read §0 docs + the `atlas-project`, `atlas-architecture`, `atlas-build-env`, `atlas-commit-style` memories.
2. Run `test assembleDebug` once to confirm the tree is green on your machine.
3. Invoke `superpowers:writing-plans`, write the Phase 5 plan, and proceed per §1's methodology.
