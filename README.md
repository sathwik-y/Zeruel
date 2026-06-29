# Zeruel — On-device Android Personal Assistant

Voice-controlled. Drives your phone across apps. **Runs fully on-device — zero bytes to the cloud.**

> ⚠️ **Trust statement (read first).** Zeruel uses Android's Accessibility Service — the most
> powerful permission Android grants. It can read every screen and tap anywhere. This is required
> to drive apps that expose no API. Everything Zeruel does is logged in a tamper-evident, on-device
> **trust ledger** you can audit. It is **open source**, **sideload-only**, and sends nothing
> anywhere. See [Security model](#security-model).

## What it is

A native-Kotlin Android assistant: always-on hotword + on-device STT → on-device LLM reasoning →
a three-tier action ladder (AppFunctions → Accessibility → Vision) → personal semantic memory →
and an MCP server so Claude Code / Codex / Cursor can drive your phone from your laptop. No cloud.

The six jobs: **Listen · Reason · Plan · Execute · Remember · Expose.**

There's a landing page that tells the whole story in [`landing/index.html`](landing/index.html), and a
90-second walkthrough in [`docs/demo-script.md`](docs/demo-script.md).

## Status

Phases 0–8 are built and merged; the companion app is usable end-to-end on-device. **102 JVM unit
tests** pass and `./gradlew test assembleDebug` is green (debug APK ≈ 99 MB, arm64-v8a).

| Phase | What landed |
|------:|-------------|
| 0 | Gradle multi-module foundation, convention plugins, version catalog, Material 3 shell, CI |
| 1 | Room schema + repositories, SQLCipher/Keystore encryption, **hash-chained trust ledger** |
| 2 | `ZeruelAccessibilityService`, `AppDriver` SDK + YAML drivers, WhatsApp driver, secure-surface guard |
| 3 | `LlmEngine` (AICore Gemini Nano + heuristic fallback), plan parser/validator, planner |
| 4 | Always-on **voice** — Vosk hotword + STT, microphone foreground service |
| 5 | **Memory** — SMS reader, ONNX MiniLM embeddings, hybrid vector + FTS search, retention/forget |
| 6 | **MCP server** — JSON-RPC over Ktor HTTP+SSE, API-key auth, every tool call ledgered |
| 7 | **Companion UI** — 5 Compose screens + the end-to-end orchestrator (text/voice → plan → act → ledger) |
| 8 | **Advanced** — learner (3 loops), macro recorder, on-device marketplace, 3-tier action ladder |
| 9 | Landing page, this README, demo script |

- Design & decisions: [`docs/superpowers/specs/`](docs/superpowers/specs/)
- Phase plans: [`docs/superpowers/plans/`](docs/superpowers/plans/)
- Product spec: [`atlas-android-assistant-spec.md`](atlas-android-assistant-spec.md)

## Build & run

- **From source:** open in Android Studio (Koala or newer) and Run, or `./gradlew assembleDebug`.
- Minimum Android 14 (API 34). Optimised for Galaxy S23 / Snapdragon 8 Gen 2.
- **On-device models are provisioned separately** (kept out of the repo): the Vosk model in
  `filesDir/vosk-model`, and the MiniLM ONNX model + vocab in `filesDir/minilm/`. Zeruel degrades
  gracefully when they are absent (voice and embeddings disable; keyword search still works).
- Grant `RECORD_AUDIO`, `READ_SMS`, and enable the Zeruel accessibility service from system settings
  to exercise voice, memory, and app-driving respectively.

## Architecture

Gradle multi-module (Kotlin DSL) with convention plugins, Hilt DI, Jetpack Compose + Material 3.
Pure-logic modules (`:core:model`, `:core:common`) are Android-free and unit-tested on the JVM.
Every device-only capability sits behind an interface with a `Fake*` implementation, so the logic
is verifiable without a phone while the real implementation runs on-device.

```
:core:model :core:common :core:designsystem :core:data
:feature:actions  :feature:reasoning  :feature:voice
:feature:memory   :feature:mcp        :feature:learner
:feature:assistant  (composition root: orchestrator + Compose UI)
:app
```

Cross-feature wiring follows a strict rule — features depend on core, never on each other — with one
deliberate exception: `:feature:assistant` is the composition root and may compose the domain
features. The MCP server stays decoupled via ports implemented by `:app` adapters.

## Security model

Sideload-only · open source (Apache 2.0) · hash-chained trust ledger · per-action trust levels ·
Keystore-encrypted memory · payment/biometric surfaces never bypassed · MCP server LAN-only and
API-key-gated · no telemetry · no cloud.

## License

Apache 2.0.
