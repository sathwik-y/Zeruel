# Local Android Personal Assistant — Full Implementation Spec

> **Working name:** TBD (placeholder: `Atlas`)
> **Status:** Spec, pre-build
> **Builder:** Sathwik Yellapragada
> **Scope:** Full implementation. No version splits in this doc — you divide later.
> **Architectural style:** Detailed but architectural. Components, flows, data shapes, dependencies, rationale. Class-level structure deferred to Claude Code.

---

## 1. What this is

A fully on-device Android personal assistant. Voice-controlled. Drives your phone autonomously across multiple apps without sending a single byte to the cloud. Runs Gemini Nano 4 locally via AICore for reasoning. Uses AppFunctions (Android's May-2026 OS-level agent API) where apps support it, accessibility services where they don't, and screenshot+vision as a last-resort fallback. Indexes your SMS/WhatsApp/Gmail/Notes into a local semantic store so it has memory. Exposes its own capabilities as an MCP server so Claude Code, Codex, and Cursor can also drive your phone from their sessions.

Six jobs it does:

1. **Listen** — always-on hotword + on-device STT
2. **Reason** — Gemini Nano 4 + local memory + intent parsing, fully on-device
3. **Plan** — three-tier action ladder (AppFunctions → Accessibility → Vision)
4. **Execute** — drive any installed app, with per-action user trust levels
5. **Remember** — semantic index across personal app content, queryable in natural language
6. **Expose** — MCP server interface so other AI tools can drive the phone too

This isn't "another voice assistant." It's the **first cohesive product that combines local-LLM reasoning, OS-level agent APIs, accessibility-driven app control, personal memory, and MCP interop into one polished Android-native app**.

## 2. What this is NOT

- Not cloud-dependent. Cloud is the fallback, not the default. Default routing prefers on-device.
- Not a wrapper around Gemini. Gemini Nano 4 is one component; the assistant is the orchestration layer above it.
- Not a generic agent framework. It's an Android app with a specific surface (your installed apps + your personal data).
- Not a Play Store distribution play. Accessibility services with broad permissions get rejected by Play Store policy review for non-disability apps. Sideload-only, GitHub-distributed.
- Not designed to compete with Google Assistant or Gemini at general knowledge. It's designed to do *what they can't* — drive your apps end-to-end with privacy guarantees.
- Not pretending it's risk-free. Aggressive use of accessibility services has security implications documented prominently.

## 3. Wedge — why this when others exist

Honest competitive landscape:

| Existing thing | What it does | What it doesn't |
|---|---|---|
| Android Use Agent (RunAnywhere) | RN demo, voice + accessibility | GPT-4 primary, RN not native, no AppFunctions, no memory, generic apps |
| Android Action Kernel | Lib + 700K-view demo | Needs OpenAI key, library not product, no memory, no UI |
| Voice Access (Google) | Voice navigation since 2018 | Generic dictation/navigation, no LLM intent, no agent loop |
| Pocket LLM / Off Grid | Local LLM chat apps | No app driving, no memory, no agent ladder |
| Tasker / MacroDroid | Rule-based automation | No LLM, manual macro authoring, no NL voice |
| Bixby / Galaxy AI | Samsung's stack | Samsung-only, closed, doesn't drive 3rd-party apps deeply |
| Mobile-use library | Embedded agent | Library/demo, not polished, no Indian apps |

**Six things in combination that nothing else has:**

1. **Hybrid 3-tier action ladder** — AppFunctions (where vendors expose them, May 2026) → Accessibility services (works everywhere) → On-device vision (last-resort for non-standard UIs). No existing tool ladders all three.
2. **Fully on-device by default** — Gemini Nano 4 via AICore. Cloud LLM is opt-in fallback, not primary.
3. **Memory layer** — semantic index over personal app data (SMS, WhatsApp, Gmail, Notes) so the assistant has context. Other tools are action-only.
4. **MCP server surface** — your phone becomes a callable MCP target. Claude Code on your laptop can ask it to *"open Swiggy and reorder last week's dosa."* Nobody else does this.
5. **Indian apps as demo corpus** — Rapido, PhonePe, Swiggy, Zomato, IRCTC, plus globals (WhatsApp, Gmail, Maps, Calendar). Founder-market advantage no Western competitor will replicate.
6. **Skill marketplace** — community-contributed app drivers. Long-term compounding moat, same play as Catalyst (Proactive MCP) and Veritas (Integration Compiler).

Long-term moat: the marketplace + Indian-app coverage. Anyone can replicate the architecture. Nobody can retroactively build the corpus of community-contributed drivers tuned to apps Western teams don't ship for.

## 4. High-level architecture

```
┌─────────────────────────────────────────────────────────────────────────────┐
│                         Android (Kotlin, native)                            │
│                                                                             │
│  ┌──────────────┐  ┌──────────────┐  ┌──────────────┐  ┌────────────────┐  │
│  │   Hotword    │→ │  On-device   │→ │  Intent      │→ │   Planner       │  │
│  │  Detector    │  │   STT        │  │  Parser      │  │  (Gemini Nano 4)│  │
│  └──────────────┘  └──────────────┘  └──────────────┘  └────────────────┘  │
│        ↑                                                       │             │
│  Always-on                                                     ▼             │
│  foreground svc                                       ┌─────────────────┐   │
│                                                       │  Action Ladder   │   │
│                                                       │  ┌───────────┐   │   │
│                                                       │  │ Tier 1    │   │   │
│                                                       │  │AppFunctions│  │   │
│                                                       │  └─────┬─────┘   │   │
│                                                       │        ↓ if N/A  │   │
│                                                       │  ┌─────────────┐ │   │
│                                                       │  │ Tier 2      │ │   │
│                                                       │  │ Accessibility│ │   │
│                                                       │  └─────┬───────┘ │   │
│                                                       │        ↓ if fail │   │
│                                                       │  ┌─────────────┐ │   │
│                                                       │  │ Tier 3      │ │   │
│                                                       │  │ Vision +    │ │   │
│                                                       │  │ MediaProj.  │ │   │
│                                                       │  └─────────────┘ │   │
│                                                       └─────────────────┘   │
│                                                                │             │
│                                                                ▼             │
│  ┌────────────────────────────────────────────────────────────────────┐    │
│  │           Per-App Drivers (pluggable skill modules)                 │    │
│  │  Rapido │ Swiggy │ PhonePe │ Zomato │ WhatsApp │ Gmail │ ... │ ext │    │
│  └────────────────────────────────────────────────────────────────────┘    │
│                                                                              │
│  ┌────────────────────────────────────────────────────────────────────┐    │
│  │              Memory Layer (semantic search)                         │    │
│  │  SMS reader │ WhatsApp scraper │ Gmail IMAP │ Notes │ Calendar      │    │
│  │  → on-device embedding model → SQLite + sqlite-vec → query engine   │    │
│  └────────────────────────────────────────────────────────────────────┘    │
│                                                                              │
│  ┌────────────────────────────────────────────────────────────────────┐    │
│  │               Trust Ledger (audit + override)                       │    │
│  │  every action shown, replayable, cryptographically chained          │    │
│  └────────────────────────────────────────────────────────────────────┘    │
│                                                                              │
│  ┌────────────────────────────────────────────────────────────────────┐    │
│  │          MCP Server (exposes phone capabilities to other agents)    │    │
│  │  HTTP+SSE listener on local network or via Tailscale                │    │
│  └────────────────────────────────────────────────────────────────────┘    │
│                                                                              │
│  ┌────────────────────────────────────────────────────────────────────┐    │
│  │            Companion UI (Jetpack Compose)                           │    │
│  │  • Conversation history  • Skill manager  • Trust ledger view       │    │
│  │  • Memory search         • Marketplace    • Settings/permissions    │    │
│  └────────────────────────────────────────────────────────────────────┘    │
└─────────────────────────────────────────────────────────────────────────────┘

                                    ↕ MCP

                        ┌─────────────────────────────┐
                        │ Claude Code / Codex / Cursor │
                        │   (driving phone remotely)   │
                        └─────────────────────────────┘
```

`ASSUMPTION:` Kotlin, Android 14+ minimum (Gemini Nano via AICore requires it), Jetpack Compose for UI. Reasoning: native-only is non-negotiable for accessibility services + AICore + AppFunctions to work reliably. RN/Flutter wouldn't reach the right APIs cleanly.

`ASSUMPTION:` Local LLM = Gemini Nano 4 via AICore. Fallback (opt-in only): Claude Sonnet API. Local embedding = MiniLM-L6-v2 INT8-quantized for sqlite-vec.

## 5. Components

### 5.1 Hotword + STT (the always-on layer)

**Responsibility:** Listen for wake word; transcribe what follows; send text to intent parser.

**Mechanics:**

- **Hotword:** Picovoice Porcupine (free for personal use, custom wake word "Hey Atlas"). Runs in a foreground service with persistent notification (Android requires this for always-on mic).
- **STT:** Picovoice Cheetah (fully on-device, streaming, supports multiple languages including Hindi/Telugu) as primary. Whisper.cpp (`small` model, ARM-optimized) as fallback for accents Cheetah struggles with.
- **Service lifecycle:** Foreground service marked `microphone` type per Android 14 requirements. Wakelock managed with battery-friendly heuristics (only when actively listening or processing).
- **Privacy:** No audio ever leaves the device. No remote endpoints involved in hotword or STT path.

**Failure modes:**

- Battery optimization kills the service → detect on next launch, show user instructions to whitelist
- Hotword false-positives → confidence threshold tunable in settings; trust ledger captures every wake event so user can audit
- Mic permission revoked mid-session → graceful degradation to text-input only

### 5.2 Intent Parser + Planner

**Responsibility:** Turn transcribed text into a structured action plan.

**Mechanics:**

- Calls **Gemini Nano 4** via AICore's `GenerateContentRequest` with a system prompt that includes:
  - Available skill registry (apps the user has enabled)
  - User's recent context (last few interactions from trust ledger)
  - Memory snippets retrieved by relevance to the intent
  - Available action primitives per skill
- Output: structured JSON plan with steps, each step naming a skill, an action, and parameters.
- Multi-step plans handled — *"reorder my Swiggy dosa and message mom that I'll be late"* generates two-step plan.

**Why on-device:** Latency (sub-second), cost (zero per invocation), privacy (your queries never leave). AICore makes this real for the first time in mid-2026.

**Tie-breaker logic:** If Nano 4 confidence is low or returns ambiguous intent, the planner asks a clarifying question instead of guessing. Audit ledger captures the ambiguity.

**Cloud fallback (opt-in, not default):**

- User can enable "use Claude API for hard intents" in settings, scoped per-skill
- Threshold-based — only invoked when on-device confidence < threshold
- Each cloud call shown in trust ledger with clear "sent to cloud" badge
- API key stored encrypted in Android keystore

### 5.3 Action Ladder (the core differentiator)

**Responsibility:** Execute a planned action against the right app, using the right mechanism.

**Three tiers, evaluated in order:**

**Tier 1 — AppFunctions (Android 16+, May 2026 onward):**

- Query Android's AppFunctionManager for the target app
- If the app exposes the needed function (e.g., Swiggy exposes `reorderLastMeal`), call it directly via the AppFunctions API
- Cleanest path — official OS-level, sandboxed, vendor-blessed
- Currently supported by a small set of apps (Samsung Gallery, Calendar, Notes, Tasks on flagship devices); list will grow
- Note that third-party-agent calling other apps' AppFunctions requires Early Access Program approval — for portfolio purposes, demo with your own Tool apps + agent app combination

**Tier 2 — Accessibility Services (works everywhere):**

- Custom `AccessibilityService` declared in manifest
- After user enables it once in Settings, the service can:
  - Read the accessibility node tree of any foreground app
  - `performGlobalAction(GLOBAL_ACTION_HOME / RECENTS / BACK / NOTIFICATIONS)`
  - Click any node by ID or text match
  - Type text into any input field
  - Scroll, swipe, gesture
  - Subscribe to events from any app (new message, button appeared, screen changed)
- Each per-app driver (§5.4) defines the node-tree selectors and action sequences for that app
- Self-healing — if a node selector breaks (app update changed IDs), driver falls back to Tier 3

**Tier 3 — Vision + MediaProjection (last resort):**

- Capture screen via MediaProjection
- Send screenshot to Gemini Nano 4 (multimodal) with prompt: *"User wants to do X. Where on this screen should I tap?"*
- Nano 4 returns coordinates + confidence
- Execute the tap via accessibility-services synthetic gesture
- Slower, less reliable, but works on any UI regardless of changes
- Used only when Tier 2 driver fails or for apps without drivers

**Captcha / biometric / payment-confirmation guard:**

- Android's secure-surface flag prevents accessibility from forwarding events to these surfaces
- Action ladder respects this — when encountered, pauses and prompts user for in-person confirmation
- Trust ledger records the human-confirmation requirement

### 5.4 Per-App Drivers (the skill modules)

**Responsibility:** Encapsulate the app-specific knowledge of how to do common actions.

**Driver structure:**

```kotlin
interface AppDriver {
    val packageName: String
    val displayName: String
    val supportedActions: List<ActionDescriptor>

    suspend fun execute(
        action: String,
        params: Map<String, Any>,
        context: AppDriverContext
    ): ActionResult
}
```

**Built-in drivers (V1 set):**

| App | Actions | Tier preference |
|---|---|---|
| **WhatsApp** | send_message, read_unread, reply_to_thread, send_to_contact, share_link | Tier 2 (accessibility) |
| **Gmail** | send_email, summarize_inbox, reply_to_email, search, mark_as_read | Tier 1 if Gmail exposes AppFunctions, else Tier 2 |
| **Maps** | navigate_to, find_nearby, share_location, get_eta | Intent-based (cleanest) |
| **Calendar** | create_event, list_today, find_free_slot, cancel_event | Tier 1 (most Calendar apps support AppFunctions) |
| **Rapido** | book_ride, cancel_ride, repeat_last_ride, check_eta | Tier 2 |
| **Swiggy** | reorder_last, search_restaurant, track_order, browse_offers | Tier 2 |
| **Zomato** | search_restaurant, reorder_last, view_orders, write_review | Tier 2 |
| **PhonePe** | send_money_to_contact, check_balance, view_recent_transactions, pay_to_upi | Tier 2 — payment confirmation always requires biometric (deliberately not bypassed) |
| **IRCTC** | check_pnr, search_trains, view_bookings | Tier 2 — booking requires manual confirmation |
| **Samsung Notes** | create_note, append_to_note, search_notes | Tier 1 (Samsung exposes AppFunctions) |
| **Phone (call)** | call_contact, redial, view_recent | Intent-based |
| **SMS** | send_sms, read_unread, summarize_thread | ContentResolver direct |

**Custom drivers:**

Users add their own two ways:

1. **Kotlin module** dropped into `~/Atlas/drivers/` — loaded via reflection at startup
2. **YAML driver** for simple apps — declarative selectors + action mappings, no code needed:

```yaml
package: com.example.app
display_name: Example App
actions:
  - name: search
    params: [query]
    steps:
      - type: launch_app
      - type: wait_for_node
        selector: { resource_id: "search_input" }
      - type: type_text
        target: "{resource_id:search_input}"
        text: "{query}"
      - type: tap
        selector: { text: "Search" }
```

**Driver health monitoring:**

- Every driver execution logs success/failure
- When success rate for an action drops (app update broke selectors), driver marked degraded in dashboard
- Auto-suggest re-recording the action via Tier 3 vision (see §5.10 macro recorder)

### 5.5 Memory Layer

**Responsibility:** Index personal app content so the assistant has context.

**Sources:**

| Source | Mechanism | What's indexed |
|---|---|---|
| SMS | ContentResolver (`content://sms`) | All messages, sender, timestamp |
| WhatsApp | Accessibility notification listener (forward-only — captures incoming messages as they arrive) | Messages from install date onward; not historical (WhatsApp E2EE means no backfill) |
| Gmail | Gmail API (OAuth) | Last N emails, sender, subject, body excerpt |
| Telegram | Official Telegram API (free) | Full history accessible |
| Notes (Samsung Notes / Keep) | ContentProvider where exposed | Note text + metadata |
| Calendar | CalendarContract | Events + descriptions |
| Clipboard history | ClipboardManager + persistent log | Last 100 copies |
| Optional: screenshots OCR | MediaProjection + on-device OCR | Image-to-text for searched screenshots |

**Pipeline:**

1. Source-specific reader extracts text + metadata
2. On-device embedding model (MiniLM-L6-v2 INT8, ~30MB, runs on NPU where available) generates vectors
3. Stored in **SQLite + sqlite-vec** extension — single embedded DB, no Postgres, no server
4. Indexed for both semantic search (vector similarity) and keyword (FTS5)
5. Per-source retention policy in settings (e.g., "keep SMS forever, WhatsApp 90 days, clipboard 7 days")

**Query interface:**

- Natural language: *"that recipe my mom sent last year"* → semantic search across SMS + WhatsApp + Notes
- Combined with intent parser — when planning, the planner *automatically* retrieves relevant memory snippets to enrich context
- Direct CLI/MCP query: *"find SMS from Sarvam team last month"* → returns ranked results

**Privacy:**

- All processing on-device. No memory data ever leaves the phone.
- Memory DB encrypted at rest via Android Keystore-managed key
- Per-source toggle in settings — user can disable any source
- "Forget X" command — delete specific entries or whole source

### 5.6 MCP Server Surface

**Responsibility:** Expose the assistant's capabilities to other AI tools (Claude Code, Codex, Cursor).

**Mechanics:**

- HTTP+SSE listener on local network port (default 8080) — accessible from your laptop on the same WiFi
- Optional Tailscale integration for cross-network access (your phone as a remote MCP target from anywhere)
- Standard MCP tool surface exposing:
  - `query_memory` — semantic search across personal data
  - `execute_skill` — run any registered app driver action
  - `read_screen` — get current screen state (text + structured)
  - `list_skills` — enumerate available app drivers
  - `recent_activity` — query trust ledger

**Auth:**

- Per-client API key generation in companion UI
- Each connected client tracked; can be revoked
- Trust ledger captures every MCP call with originating client

**Use case examples:**

- Claude Code on laptop: *"What did my boss say in Slack about the Marathon project this week?"* → MCP call → phone queries memory → returns
- Claude Code: *"Open Swiggy and reorder last week's dosa"* → MCP call → phone executes skill → confirms
- Cursor while debugging: *"Send the stack trace to the team on WhatsApp"* → MCP call → phone composes + sends

**Why this is the differentiator:** No other Android assistant exposes itself as an MCP server. Your phone becomes a callable agent target from the desktop ecosystem. That's the cross-platform agent loop nobody else has shipped.

### 5.7 Trust Ledger

**Responsibility:** Every action the assistant takes is logged, replayable, dismissable, and cryptographically chained.

**Structure:**

```json
{
  "id": "uuid",
  "timestamp": "2026-06-13T12:34:56+05:30",
  "trigger": "voice|mcp|manual|scheduled",
  "trigger_source": "user|claude_code|codex|cursor|webhook",
  "intent": "Open Swiggy and reorder last dosa",
  "plan": [...],
  "execution_steps": [
    {
      "step": "launch_swiggy",
      "tier": "tier_2_accessibility",
      "result": "success",
      "duration_ms": 432,
      "screenshot_s3_key": null,
      "node_selectors_used": [...]
    },
    ...
  ],
  "outcome": "completed|failed|cancelled|requires_manual",
  "user_acknowledged": false,
  "prev_hash": "sha256:...",
  "entry_hash": "sha256:..."
}
```

**Surface:**

- Companion UI's "Activity" tab shows timeline
- Each entry expandable to full execution detail
- "Replay" button for safe (read-only) actions
- "Report this was wrong" button feeds back to learner (§5.8)
- Filter by trigger source, outcome, app
- Export to JSON

**Trust levels per skill action:**

- **Level 0 — Ask every time** (default for new skills/actions)
- **Level 1 — Auto-execute, notify**
- **Level 2 — Auto-execute silently, log only**
- **Level 3 — Auto-execute even when triggered remotely via MCP**

Users start every skill at Level 0. Climbing requires explicit per-action setting. Same trust-ladder pattern as Catalyst.

**Cryptographic chain:** Each ledger entry hashes the prior entry's hash. Tamper-evident. Daily root committable to a private git repo if user wants the strongest guarantee.

### 5.8 Learner

**Responsibility:** Improve over time from user behavior.

**Three loops:**

1. **Driver self-healing** — when an action fails at Tier 2 (selector broke) but succeeds at Tier 3 (vision), the learner generates a new selector hypothesis from the screen state where vision succeeded. Proposes a driver update in settings.
2. **Intent disambiguation** — when the planner asks a clarifying question and the user picks one option, the learner records the pattern. Next time the same ambiguity arises, the previously-chosen option ranks higher.
3. **Trust suggestions** — when an action has succeeded N times at Level 0 without issue, the learner suggests promoting it to Level 1.

All learning is per-user, on-device. No federated learning, no cloud aggregation.

### 5.9 Companion UI (Jetpack Compose)

**Pages:**

- **Home** — recent activity feed, quick-action shortcuts, system status (services running, memory size, NPU active)
- **Conversation** — chat-style interface showing past voice + text interactions, can also send text-only requests
- **Memory** — search bar across all indexed personal data; results show source + timestamp + snippet
- **Skills** — list of installed app drivers, enable/disable, health monitoring, marketplace browse
- **Activity / Trust Ledger** — full audit timeline
- **Marketplace** — community-contributed skills, install with one tap
- **Settings** — permissions, hotword config, fallback LLM, retention policies, MCP server config, trust ladder per skill, export/backup

**Styling:**

`ASSUMPTION:` Material 3, dark-mode default, dynamic color where available. Compose-native; no design framework. Same aesthetic family as Zanzo.

### 5.10 Macro Recorder

**Responsibility:** Let users teach the assistant new skills by demonstrating them once.

**Mechanics:**

- User taps "Record a new skill"
- Companion UI prompts: *"Show me what to do. Speak as you go."*
- Captures: screen frames + accessibility events + spoken narration
- After user stops:
  - Voice narration → intent description via Nano 4
  - Frame sequence + accessibility events → action sequence in driver YAML
  - Generated skill saved as draft for user review
  - User can name it, edit it, test it before saving

**Why this matters:** The marketplace seeds itself. Power users record macros for apps that don't have drivers. They share. Same compounding-corpus play.

### 5.11 Skill Marketplace

**Responsibility:** Community-contributed skills (drivers + macros).

**Mechanics:**

- Separate GitHub repo (`atlas-skills/`) serving as the registry
- Each skill is a directory: `manifest.json` + driver YAML/Kotlin + screenshots + tests
- Skills installable from companion UI with one tap (downloads + sandboxed install)
- Permission manifest shown clearly: *"This skill will: read your contacts, access Swiggy app, send messages on your behalf"*
- LLM moderation pass on submissions for malicious patterns
- Browsing by category, language (drivers for Hindi-speaking apps separately discoverable), rating
- Auto-update with semver respected

**Why this is the long-term moat:** Anyone can build a voice-controlled Android agent. Nobody can rebuild a curated skill library with 200+ working drivers for global + Indian apps overnight.

## 6. Data model (local Room/SQLite)

### `interactions`

| column | type | notes |
|---|---|---|
| `id` | UUID PK | |
| `timestamp` | datetime | |
| `trigger_type` | enum | `voice`, `text`, `mcp`, `scheduled` |
| `trigger_source` | text | MCP client name or "user" |
| `raw_input` | text | transcribed speech or text |
| `intent` | text | parsed intent |
| `plan_json` | text | structured plan |
| `outcome` | enum | `completed`, `failed`, `cancelled`, `requires_manual` |

### `executions`

| column | type | notes |
|---|---|---|
| `id` | UUID PK | |
| `interaction_id` | UUID FK → interactions | |
| `step_index` | int | |
| `skill_name` | text | |
| `action_name` | text | |
| `params_json` | text | |
| `tier_used` | enum | `appfunctions`, `accessibility`, `vision` |
| `result` | enum | `success`, `fail`, `degraded` |
| `duration_ms` | int | |
| `error_log` | text | |
| `screenshot_path` | text | nullable; only stored if user opted in |

### `skills`

| column | type | notes |
|---|---|---|
| `id` | UUID PK | |
| `package_name` | text | |
| `display_name` | text | |
| `version` | text | semver |
| `source` | enum | `builtin`, `marketplace`, `user_recorded` |
| `trust_level` | enum | `ask_every_time`, `auto_notify`, `auto_silent`, `auto_remote` |
| `enabled` | bool | |
| `health_score` | float | rolling success rate |
| `manifest_json` | text | full driver definition |

### `memory_entries`

| column | type | notes |
|---|---|---|
| `id` | UUID PK | |
| `source` | enum | `sms`, `whatsapp`, `gmail`, `telegram`, `notes`, `calendar`, `clipboard`, `ocr` |
| `external_id` | text | source's own ID for dedup |
| `subject` | text | sender / context |
| `content` | text | body |
| `metadata_json` | text | timestamps, recipients, etc. |
| `embedding` | blob | INT8-quantized vector |
| `indexed_at` | datetime | |
| `retention_expires_at` | datetime | null = forever |

### `audit_chain`

| column | type | notes |
|---|---|---|
| `id` | UUID PK | |
| `linked_interaction_id` | UUID FK | |
| `prev_hash` | text | |
| `entry_hash` | text | sha256 |
| `entry_data` | text | JSON snapshot |
| `created_at` | datetime | |

### `mcp_clients`

| column | type | notes |
|---|---|---|
| `id` | UUID PK | |
| `name` | text | user-set label |
| `api_key_hash` | text | argon2 |
| `created_at` | datetime | |
| `last_used_at` | datetime | |
| `permissions_json` | text | which skills accessible |

### `learner_suggestions`

| column | type | notes |
|---|---|---|
| `id` | UUID PK | |
| `suggestion_type` | enum | `selector_update`, `intent_pattern`, `trust_promotion` |
| `rationale` | text | |
| `evidence_interaction_ids` | text | JSON array |
| `proposed_change_json` | text | |
| `status` | enum | `pending`, `accepted`, `rejected` |

## 7. Data flow

### Voice action (happy path)

1. User says: *"Hey Atlas, reorder my last Swiggy dosa."*
2. Hotword service detects "Hey Atlas" → activates STT
3. Cheetah transcribes the rest → "reorder my last Swiggy dosa"
4. Intent parser sends to Gemini Nano 4 via AICore with system context (available skills, recent interactions, relevant memory snippets)
5. Nano 4 returns plan: `[{skill: "swiggy", action: "reorder_last"}]`
6. Action ladder evaluates: Swiggy doesn't expose AppFunctions → Tier 2
7. Swiggy driver executes accessibility-driven sequence: launch app → tap "Orders" → tap "Reorder" on most recent → confirm
8. Each step logged to executions table
9. Outcome `completed` → interaction marked successful, ledger entry committed with hash chain
10. Audio response: *"Reordered your dosa. It'll arrive in 25 minutes."*

### MCP-triggered action

1. User in Claude Code at their laptop: *"My phone, can you check if there's a Telegram message from Sarvam team about the call analyzer?"*
2. Claude Code calls the phone's MCP server: `query_memory` with query "Sarvam team call analyzer"
3. Phone receives, executes memory search across Telegram + WhatsApp + Gmail
4. Returns top 3 matches with snippets
5. Claude Code presents results in laptop UI
6. Trust ledger records: MCP-triggered query, source=claude_code, no action taken (just query)

### Recording a new skill (macro recorder)

1. User opens companion UI → "Record New Skill"
2. Names it "Top up my Airtel" → starts recording
3. Performs the steps: opens Airtel app, navigates to recharge, picks plan, sees payment screen, stops recording
4. Macro recorder processes:
   - Captures every accessibility event sequence
   - OCRs key screens
   - User's voice narration parsed for action labels
5. Generates draft YAML driver
6. User reviews + edits + tests once → saves
7. Skill available; can be invoked by voice or MCP

## 8. External dependencies

| Dependency | Purpose | Why this one |
|---|---|---|
| Kotlin + Android SDK 34+ | Native development | Required for AICore, AppFunctions |
| AICore SDK (Gemini Nano 4) | On-device LLM | Newest, fastest, free |
| AppFunctions API | Tier 1 action ladder | Native, vendor-blessed |
| Picovoice Porcupine | Wake word | Free for personal, on-device |
| Picovoice Cheetah | STT | On-device streaming, multilingual |
| whisper.cpp (ARM) | STT fallback | Fallback for harder accents |
| sqlite-vec | Vector store | Embedded, no server, fast |
| MiniLM-L6-v2 INT8 ONNX | Embedding model | 30MB, runs on NPU |
| Jetpack Compose + Material 3 | UI | Standard |
| Room | DB ORM | Standard |
| WorkManager | Background tasks | Standard |
| OkHttp + Ktor | MCP HTTP/SSE | Standard |
| JGit (optional) | Audit chain commit to git | Optional advanced feature |
| Hilt | DI | Standard |
| ONNX Runtime Mobile | Run embedding model on NPU/CPU | Cross-vendor (MediaTek, Qualcomm, Tensor) |
| Android Keystore | Encrypt memory DB + API keys | Standard |
| Tailscale Android SDK | Optional cross-network MCP | When user wants remote access |

## 9. Cost model

**Self-hosted (the only mode):**

- $0 LLM cost — Gemini Nano 4 is free, runs on device
- $0 STT cost — Picovoice free tier covers personal use; Whisper.cpp is fully free
- $0 hosting cost — runs on the user's phone
- $0 embedding cost — on-device
- Storage: ~500MB for app + models + index for a power user
- Battery: foreground service draws power. Tunable in settings.

**Optional cloud fallback (opt-in):**

- Claude API for hard intents: <$0.10/day at typical usage if user enables it
- That's it. No other cloud cost ever.

## 10. Security and trust — explicit

**Threat model:** This app has accessibility-service permissions — i.e., it can read every screen and click anywhere. That's the most powerful permission Android grants. Treat it accordingly.

**What we do:**

- **Sideload-only.** Play Store policy review rejects broad-accessibility apps for non-disability use. Distributed via GitHub releases.
- **Open source.** Every line of code is auditable. README leads with this.
- **Trust ledger.** Every action is logged with cryptographic chain. Users can verify exactly what happened.
- **Trust levels per skill.** New skills default to "ask every time." Climbing requires explicit user action.
- **Sandboxed marketplace skills.** Skills can't escape their declared permissions; manifest checked at install.
- **Encrypted memory DB** with Android Keystore-managed key.
- **No telemetry.** Period.
- **No remote update mechanism without user consent.** App updates only via GitHub releases (user pulls).

**What users should know:**

- Granting accessibility permissions is powerful. Use a separate Android user profile for testing if paranoid.
- Cloud-fallback (when enabled) sends intents to Anthropic — that's the one exception to "fully local."
- MCP server exposes capabilities on local network. Use API keys; revoke when not in use.
- Payment confirmation surfaces (PhonePe, banking) are NOT bypassed — biometric/PIN always required.

## 11. Open questions Claude Code should ask before starting

1. **Which 7 app drivers do you want as the V1 demo set?** Suggest: WhatsApp, Gmail, Swiggy, Rapido, PhonePe, Calendar, Notes — your daily-use apps.
2. **Cloud fallback enabled by default or off?** Recommend: off. User opts in explicitly.
3. **Macro recorder in V1 or later?** Recommend: V1 — it's what seeds the marketplace.
4. **MCP server default port + auth flow?** Suggest: 8080, API-key-only, optional Tailscale integration.
5. **Hotword: "Hey Atlas" or user-customizable?** Custom is slightly more work in Porcupine but worth it.
6. **Whisper.cpp model size for fallback?** `small` (~140MB, balances quality + size) recommended.
7. **Marketplace launch: empty day-1, or seed with 5 hand-built skills?** Strongly recommend seeded.

## 12. Risks and mitigations

| Risk | Mitigation |
|---|---|
| Accessibility services usage flagged by Play Store | Sideload-only by design. README explicit. |
| Battery drain from always-on hotword | Tunable sensitivity; user can switch to manual-launch mode |
| App UIs change and break drivers | Self-healing via Tier 3 vision fallback + learner suggestions |
| Apps detect automation and ban accounts (PhonePe, banking) | Payment apps require biometric — we deliberately don't bypass. Risk concentrated in social apps. |
| Gemini Nano 4 not available on user's device | Check at install; cloud fallback as alternative path |
| AppFunctions limited to a few apps in 2026 | Tier 2 is the workhorse anyway; Tier 1 grows over time |
| Memory DB grows unbounded | Per-source retention policies; default 90 days for high-volume sources |
| Marketplace skill malicious | LLM prefilter, permission manifest shown clearly, sandboxed loading |
| Cross-OEM fragmentation (Samsung One UI vs Pixel vs MIUI) | Test on three OEMs; Tier 3 vision handles edge cases |
| User grants accessibility, forgets, third-party app exploits it | Add re-prompt every 30 days; show recent usage |

## 13. README content

1. The pitch (§3 wedge) in one paragraph
2. **Trust statement leading the README**: "This app has accessibility-service permissions. Here's exactly what that means, why it's necessary, and what we do to make it auditable."
3. 30-second demo video: voice command → action → ledger entry, ideally three apps in one minute
4. Honest comparison (§3 table)
5. Setup: download APK, sideload, walk through accessibility permission grant + AICore enable
6. Quick-start: a built-in skill works in <5 minutes
7. Architecture diagram (§4)
8. Writing custom skills (link to driver SDK guide)
9. Marketplace link
10. Security model (§10 summary)
11. License: Apache 2.0
12. Acknowledgments: Picovoice, ONNX Runtime, AICore, the AGENTS.md ecosystem

## 14. What "done" means

Demo video script:

1. *"Most voice assistants either don't drive your apps or send everything to the cloud. I built one that does both — and neither."*
2. Hold up an Android phone, no SIM, airplane mode. *"Watch this run with zero network."*
3. Voice: *"Hey Atlas, reorder my last Swiggy dosa."* App launches, navigates, confirms. Done in 6 seconds.
4. Voice: *"Send Mom on WhatsApp that I'll be late by 30 minutes."* Composed, sent.
5. Voice: *"What did the Sarvam team say last week about the call analyzer?"* — memory query returns three results, summarized.
6. Switch to laptop. Open Claude Code. Type: *"Ask my phone what's on my calendar today and book me a Rapido to the first meeting."* Watch the MCP call go to phone, phone executes, response flows back.
7. Show trust ledger: every action timestamped, replayable.
8. Show marketplace: install a community-contributed "top up my Airtel" skill in one tap.
9. *"Fully on-device, open source, your phone driven by your voice or your laptop's agent. That's the entire pitch."*

That's the demo. That's the FAANG conversation.

## 15. Explicitly out of scope

- iOS port (Android-only; iOS doesn't permit equivalent accessibility access)
- Continuous screen recording / "Recall for Android" — security/battery cost too high for V1
- Federated learning across users
- Banking app deep integration beyond read-only (payment confirmation always biometric)
- Replacing default phone assistant (Google Assistant / Bixby) — coexists, doesn't replace
- Cross-device sync of memory (single device; backup-restore is fine but no real-time sync)
- Smart home / IoT — Google Home + Matter cover this
- Mobile games automation — different domain, different risks

---
