# Phase 9 — Landing Page Implementation Plan

> REQUIRED SUB-SKILL: superpowers:executing-plans. Checkbox steps.

**Goal:** A distinctive static landing page that tells the Atlas story (on-device, zero-cloud, the action ladder, the tamper-evident trust ledger, voice, memory, MCP), plus a refreshed README and a demo script. Plain web — fully buildable/previewable in-sandbox; no framework, no build step.

**Design direction (from frontend-design skill — reviewed, non-default):**
- **Palette "device at night / instrument panel":** base `#0C1016`, surface `#151B24`, raised `#1B232E`, text `#E7EBF2`, muted `#8793A6`, hairline `#26303C`; warm status-LED accent `#F0B25A`; functional verified-green `#5FD0A8` (ledger ticks only).
- **Type:** Space Grotesk (display) · IBM Plex Sans (body) · IBM Plex Mono (hashes/data), via Google Fonts.
- **Signature element:** the hash-chained **trust ledger** column — blocks linked `prevHash → entryHash` with verified ticks, revealed on scroll.
- **Justified staging:** the on-device pipeline is a real sequence → staged markers only there.

## Global Constraints
Static HTML/CSS/vanilla-JS only; no network calls at runtime except the Google Fonts stylesheet. Responsive to mobile; visible keyboard focus; `prefers-reduced-motion` respected; semantic HTML. Copy is plain, technical, from the reader's side. No AI/Claude signature in commits.

## File Structure
```
landing/index.html      semantic structure + content
landing/styles.css      the design system (tokens + components)
landing/app.js          scroll-reveal (IntersectionObserver) + reduced-motion guard
README.md               refreshed to reflect Phases 0–8
docs/demo-script.md     a 90-second on-device demo script
```

## Sections (index.html)
1. **Header** — wordmark `atlas` + mono nav (How it works / Ladder / Ledger / Stack) + "On-device" pill.
2. **Hero** — eyebrow `ON-DEVICE · ZERO CLOUD · ZERO ACCOUNT`; thesis headline; one-line subhead; a device frame showing a "Hey Atlas" exchange; primary CTA "Read the architecture" + secondary "View on GitHub".
3. **Pipeline** — the 6 jobs Listen · Reason · Plan · Execute · Remember · Expose as an ordered flow (staged markers justified).
4. **Action ladder** — three tiers (AppFunctions / Accessibility / Vision) as a literal tiered visual, noting Tier 2 is the live workhorse, 1 & 3 feature-detected.
5. **Trust ledger (signature)** — the animated hash-chain column with intent · outcome · truncated hashes · verified ticks; copy on tamper-evidence.
6. **Capabilities** — quiet cards: Voice (Vosk), Memory (ONNX MiniLM + FTS), MCP server (Ktor, LAN-only), Drivers (YAML).
7. **Stack / engineering** — Kotlin + Compose, AICore Gemini Nano, Vosk, ONNX MiniLM, SQLCipher, Room, Ktor MCP; multi-module; "102 on-device unit tests."
8. **Footer** — sideload-only, Apache-2.0, no telemetry.

## Tasks
- [ ] **Task 1:** `landing/index.html` + `landing/styles.css` (tokens + hero + header). Verify structure (open/inspect).
- [ ] **Task 2:** Pipeline + action-ladder sections.
- [ ] **Task 3:** Trust-ledger signature section + `landing/app.js` (scroll reveal, reduced-motion).
- [ ] **Task 4:** Capabilities + stack + footer; responsive + a11y pass.
- [ ] **Task 5:** Refresh `README.md` (Phases 0–8, real architecture, run instructions) + `docs/demo-script.md`.
- [ ] **Task 6:** Final review (no console errors in JS by inspection; valid HTML; commit + merge `--no-ff`).

## Done When
- `landing/` renders a cohesive, on-brand page with the hash-chain signature; responsive + reduced-motion + keyboard-focusable.
- README reflects the finished build; demo script present.
- Merged to main `--no-ff`. (No Gradle impact; the app build stays green.)

## Self-Review
- **Spec (design doc P9):** static landing site ✅, README polish ✅, demo script ✅, plain web buildable here ✅.
- **Anti-default:** warm amber on blue-slate (not near-black+acid-green), Space Grotesk/IBM Plex (not Inter/Tiempos), hash-chain signature specific to Atlas.
- **Risk:** none to the app; pure static assets. Fonts load from Google Fonts (the one external request) — acceptable for a marketing page (the *app* remains zero-cloud).
```
