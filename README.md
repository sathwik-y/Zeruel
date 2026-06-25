# Atlas — On-device Android Personal Assistant

Voice-controlled. Drives your phone across apps. **Runs fully on-device — zero bytes to the cloud.**

> ⚠️ **Trust statement (read first).** Atlas uses Android's Accessibility Service — the most
> powerful permission Android grants. It can read every screen and tap anywhere. This is required
> to drive apps that expose no API. Everything Atlas does is logged in a tamper-evident, on-device
> **trust ledger** you can audit. It is **open source**, **sideload-only**, and sends nothing
> anywhere. See [Security model](#security-model).

## What it is

A native-Kotlin Android assistant: always-on hotword + on-device STT → on-device LLM reasoning →
a three-tier action ladder (AppFunctions → Accessibility → Vision) → personal semantic memory →
and an MCP server so Claude Code / Codex / Cursor can drive your phone from your laptop. No cloud.

The six jobs: **Listen · Reason · Plan · Execute · Remember · Expose.**

## Status

Under active construction, built phase-by-phase. Every push produces an installable debug APK via
CI (see the **Actions** tab → latest run → `atlas-debug-apk`).

- Design & decisions: [`docs/superpowers/specs/`](docs/superpowers/specs/)
- Phase plans: [`docs/superpowers/plans/`](docs/superpowers/plans/)
- Product spec: [`atlas-android-assistant-spec.md`](atlas-android-assistant-spec.md)

**Done so far:** Phase 0 — Gradle multi-module foundation (convention plugins, version catalog),
JVM-tested core modules, Material 3 Compose app shell, CI building the APK.

## Build & run

- **Easiest:** download the latest `atlas-debug-apk` artifact from the **Actions** tab and sideload
  onto an Android 14+ device.
- **From source:** open in Android Studio (Koala or newer) and Run, or `./gradlew assembleDebug`.
- Minimum Android 14 (API 34). Optimised for Galaxy S23 / Snapdragon 8 Gen 2.

## Architecture

Gradle multi-module (Kotlin DSL) with convention plugins, Hilt DI, Jetpack Compose + Material 3.
See the [design doc](docs/superpowers/specs/) for the full module map. Pure-logic modules
(`:core:model`, `:core:common`) are Android-free and unit-tested on the JVM.

## Security model

Sideload-only · open source (Apache 2.0) · hash-chained trust ledger · per-action trust levels ·
Keystore-encrypted memory · payment/biometric surfaces never bypassed · no telemetry · no cloud.

## License

Apache 2.0.
