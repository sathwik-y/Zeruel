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

- **How to test & use it (end to end):** [`docs/TESTING.md`](docs/TESTING.md)
- **Full technical reference (everything):** [`docs/TECHNICAL.md`](docs/TECHNICAL.md)

## Status

Phases 0–10 are built and merged; the assistant runs **end-to-end on-device** — type or talk, it
plans, gates the action on the trust ladder, drives the app, and records the result. **144 JVM unit
tests** pass and `./gradlew test assembleDebug` is green (self-contained debug APK ≈ 154 MB,
arm64-v8a — the voice + memory models are bundled in). On-device
paths (AICore, mic/Vosk, ONNX, accessibility, MCP-over-LAN) are compile-verified here and proven on
the Galaxy S23.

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
| 10 | **Wire-up** — voice→assistant→speech bridge, tap-to-talk, **trust-ladder enforcement** + confirm flow, MCP foreground service, de-stubbed `execute_skill`/`read_screen`, model-import UX, skills/trust + learner Settings |

- Design & decisions: [`docs/superpowers/specs/`](docs/superpowers/specs/)
- Phase plans: [`docs/superpowers/plans/`](docs/superpowers/plans/)
- Product spec: [`atlas-android-assistant-spec.md`](atlas-android-assistant-spec.md)

## Build & run

- **From source:** open in Android Studio (Koala or newer) and Run, or `./gradlew assembleDebug`
  and sideload `app/build/outputs/apk/debug/app-debug.apk`. Minimum Android 14 (API 34); tuned for
  the Galaxy S23 (arm64-v8a only).

### First-run setup (about five minutes)

1. **Install & open** the APK.
2. **Grant permissions** — Zeruel requests microphone, SMS, and notifications on first launch (all
   on-device).
3. **Enable accessibility** — Settings tab → *Services & access* → *Enable accessibility service*.
4. **Models are bundled** — the Vosk (voice, ~40 MB) and MiniLM (semantic memory, ~15 MB) models
   ship *inside* the APK and unpack themselves on first launch. Nothing to download or import.
   *(Settings → Models still lets you re-import a different model if you ever want to.)*
5. **Try it:**
   - **Type** in the Chat tab: *"message Amma on WhatsApp that I'm running late."* Because the skill
     starts at **ASK_EVERY_TIME**, Zeruel shows *"About to: whatsapp.send_message — confirm"*; tap
     **Confirm & run**. Raise its trust in *Settings → Skills & trust* to skip the prompt.
   - **Tap the mic** in Chat for one-shot voice (no wake word needed), or start *Voice listening* in
     Settings to use **"Hey Zeruel."**
   - **Search memory** in the Memory tab; **verify the ledger** in the Activity tab.
   - **MCP:** start the *MCP server* toggle in Settings, register a client to get a one-time API key,
     then call it from Claude Code on the same LAN.

Zeruel degrades gracefully when a model or permission is absent — the affected capability simply
disables; nothing phones home.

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
