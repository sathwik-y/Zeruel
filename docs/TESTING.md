# Zeruel — How to test & use it (end to end)

A quick, practical guide. Everything runs **on the phone** — no cloud, no account.

## What you need
- A **Galaxy S23** (or any Android 14+ / API 34 device, arm64).
- The **`app-debug.apk`** from the [latest release](https://github.com/sathwik-y/Zeruel/releases/latest) (~154 MB — the voice + memory models are inside it).
- ~5 minutes. No SIM / Wi-Fi needed for the core demo (it's fully offline).

## Install (one time)
- **Sideload** the APK (Files app → tap the APK → allow "install unknown apps" for your browser/file manager).
- On first launch, **accept the prompts**: microphone, SMS, notifications.
- **Enable accessibility:** Settings tab → *Services & access* → **Enable accessibility service** → toggle "Zeruel" on (system will warn it can read the screen — that's required to drive apps).
- **Models are already bundled** — they unpack themselves on first launch. Nothing to download or import.
- *(Optional)* In Settings → *Services & access*, turn on **Voice listening** (for the wake word) and/or the **MCP server**.

## Try each path

### 1. Text → drive an app (with the safety gate)
- Open the **Chat** tab, type: **`message Amma on WhatsApp that I'm running late`**.
- Zeruel plans on-device, then — because every skill starts at **ASK_EVERY_TIME** — pauses with **"About to: whatsapp.send_message — confirm to run."**
- Tap **Confirm & run** → it opens WhatsApp via accessibility, types, sends, and replies **"Done."**
- ✅ *Success:* the message is composed/sent in WhatsApp, and an entry appears in the **Activity** tab.

### 2. Voice
- **Reliable path — tap-to-talk:** in Chat, tap the **mic** icon and speak your request. (One-shot capture; no wake word needed.)
- **Hands-free:** turn on **Voice listening** in Settings and say **"Hey Zeruel"** then your command. *Note:* the offline speech model doesn't reliably spot the coined word "Zeruel" — tap-to-talk is the dependable demo path.
- ✅ *Success:* your speech becomes a request, runs the same plan→confirm→act flow, and Zeruel **speaks** the reply.

### 3. Memory search (over your SMS)
- Your SMS are indexed on-device automatically once you grant SMS access.
- Open the **Memory** tab and search by meaning, e.g. **`dinner`** or **`that OTP from the bank`**.
- ✅ *Success:* relevant messages surface with source + snippet. *(If results feel keyword-only, see the note at the bottom.)*

### 4. The trust ladder (turn off the prompts)
- Settings → **Skills & trust** → tap **Change** on *WhatsApp* to raise its level (ASK_EVERY_TIME → AUTO_NOTIFY → …).
- Now re-run step 1 — it executes **without** the confirm prompt.
- ✅ *Success:* trust level changes; behavior changes accordingly.

### 5. Trust ledger (proof)
- Open the **Activity** tab — every action is listed (voice/text/MCP, intent, outcome).
- Tap **Verify chain** → it confirms the SHA-256 hash chain is intact (tampering would fail this).

### 6. MCP — drive the phone from your laptop *(optional)*
- Settings → turn on **MCP server (LAN :8765)** and **register a client** → copy the one-time API key.
- From a laptop on the **same Wi-Fi**: `POST http://<phone-ip>:8765/rpc` with header `X-API-Key: <key>`, JSON-RPC `tools/call` → `query_memory`.
- ✅ *Success:* the result returns, and the call shows up in the Activity ledger.

## Troubleshooting
- **"accessibility service not connected"** → enable it in Settings → Services & access (or tap the banner on the Home tab). Android won't let the app turn this on for you.
- **"missing 'to'" / wrong recipient** → the planner now parses everyday phrasing ("send a greeting msg to Bhargav on WhatsApp"). If reasoning still feels rigid, the bundled on-device LLM (Qwen2.5-0.5B via MediaPipe) may not have loaded — planning falls back to a deterministic matcher.
- **"… not found — on screen: …"** → a WhatsApp UI element wasn't found; the failure prints what *was* on screen so the selectors can be pinned to your WhatsApp version. Paste it to the maintainer.
- **Nothing happens on a WhatsApp command** → make sure WhatsApp is installed, the contact name is searchable, and you confirmed the action.
- **Voice does nothing** → grant the mic permission; use tap-to-talk; check the model shows "ready" on the Home tab.
- **Memory search feels keyword-only** → the bundled semantic model is INT8-quantized for size; if semantic ranking is weak on your device, tell the maintainer to swap in the full-precision model. Keyword/full-text search always works.
- **Re-index SMS manually** → Settings → Models → **Re-index my SMS**.

> **Reasoning:** Zeruel prefers its bundled on-device LLM (Qwen2.5-0.5B, no allowlist), uses Gemini Nano/AICore where the device supports it, and otherwise falls back to a deterministic heuristic planner. All three are fully on-device.

> **Reminder:** real-hardware testing. The automated tests cover the logic; your S23 is the proof for the device paths (LLM inference, mic, accessibility tapping). Report anything odd — WhatsApp failures now include an on-screen snapshot to make that easy.
