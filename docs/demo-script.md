# Zeruel — 90-second demo script

A tight, on-device walkthrough for a Galaxy S23. Everything below runs with Wi-Fi and mobile data
**off** — the point is that nothing leaves the phone. Have the Vosk and MiniLM models provisioned,
`READ_SMS` granted, and the Zeruel accessibility service enabled before you start.

## 0:00 — Frame it (10s)
> "This is Zeruel. It's an Android assistant that runs entirely on the phone — the wake word, the
> speech recognition, the reasoning, and the app automation. No cloud, no account. Watch the
> airplane-mode icon stay on the whole time."

Turn airplane mode on (leave the accessibility service running).

## 0:10 — Voice → action (25s)
1. Say **"Hey Zeruel."** The listening indicator lights up.
2. Say **"message Amma on WhatsApp that I'm running late."**
3. Zeruel transcribes, plans on-device, opens WhatsApp via the accessibility ladder, types, and
   sends. It replies **"Done — recorded in the ledger."**

> "That was Vosk for speech, Gemini Nano via AICore for the plan, and the accessibility action
> ladder driving WhatsApp — all local."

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
