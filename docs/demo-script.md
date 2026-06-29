# Zeruel — 90-second demo script

A tight, on-device walkthrough for a Galaxy S23. Everything below runs with Wi-Fi and mobile data
**off** — the point is that nothing leaves the phone. The voice + memory models are **bundled in the
APK** (nothing to import). Before you start: accept the mic/SMS/notification prompts and enable the
Zeruel accessibility service in **Settings → Services & access**.

## 0:00 — Frame it (10s)
> "This is Zeruel. It's an Android assistant that runs entirely on the phone — the wake word, the
> speech recognition, the reasoning, and the app automation. No cloud, no account. Watch the
> airplane-mode icon stay on the whole time."

Turn airplane mode on (leave the accessibility service running).

## 0:10 — Voice → action, with a safety gate (30s)
1. In the **Chat** tab, **tap the mic** (the most reliable path — see note) and say
   **"message Amma on WhatsApp that I'm running late."** *(Or start "Voice listening" in Settings and
   say "Hey Zeruel" first.)*
2. Zeruel transcribes and plans on-device, then — because the WhatsApp skill is still at
   **ASK_EVERY_TIME** — pauses with **"About to: whatsapp.send_message — confirm to run."**
3. Tap **Confirm & run.** It opens WhatsApp via the accessibility ladder, types, sends, and speaks
   **"Done."**

> "That was Vosk for speech and an on-device plan — but notice it asked before acting. Every skill
> starts at 'ask every time'; you raise the trust in Settings when you're ready. Nothing ran until I
> confirmed."

> **Wake-word note:** Vosk's small lexicon doesn't reliably spot the coined word "Zeruel", so the
> mic button (one-shot capture) is the dependable demo path. The always-on "Hey Zeruel" hotword is
> wired and works best once a custom acoustic model is provisioned.

## 0:35 — Memory (20s)
1. Open the **Memory** tab.
2. Search **"dinner"** (paraphrase, not keywords).
3. Show the relevant SMS surfacing by meaning — ONNX MiniLM embeddings plus full-text search,
   indexed on-device.
4. Tap **Settings → Forget all SMS** to show retention control.

## 0:55 — The trust ledger (20s)
1. Open the **Activity** tab — every action, including the WhatsApp send, is listed.
2. Tap **Verify chain**. It reports the hash chain is intact.

> "Each entry binds its SHA-256 to the previous one. If anything tampered with a past record, this
> check would fail. Tampering is provable, not hidden."

## 1:15 — Expose to Claude Code (15s)
1. Open **Settings → MCP server**, register a client, and reveal the one-time API key.
2. From a laptop on the same LAN: `POST http://<phone-ip>:8765/rpc` with `X-API-Key`, calling
   `tools/call` → `query_memory`.
3. Show the result come back — and the call appear in the Activity ledger.

> "Zeruel is also an MCP server. Claude Code can query memory and drive the phone over the LAN —
> authenticated, and every call written to that same ledger."

## 1:30 — Close
> "Six jobs — listen, reason, plan, execute, remember, expose — and all of it on the device."

---

### Fallback notes
- **No models provisioned?** Voice and semantic search disable cleanly; keyword search still works,
  and the planner falls back to its deterministic heuristic. Demo the text input in the Chat tab.
- **Accessibility off?** The orchestrator returns "accessibility service not connected" and ledgers
  the failure — a good moment to show graceful degradation and the audit trail.
