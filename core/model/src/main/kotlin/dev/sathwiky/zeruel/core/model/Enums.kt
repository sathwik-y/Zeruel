package dev.sathwiky.zeruel.core.model

/** How an interaction was triggered. */
enum class TriggerType { VOICE, TEXT, MCP, SCHEDULED }

/** The three rungs of the action ladder, in preference order. */
enum class Tier { APPFUNCTIONS, ACCESSIBILITY, VISION }

/** Final outcome of an interaction. */
enum class Outcome { COMPLETED, FAILED, CANCELLED, REQUIRES_MANUAL }

/**
 * Per-action trust ladder. Ordinal order is meaningful: ASK_EVERY_TIME (0) is the safest
 * default; climbing requires explicit user action.
 */
enum class TrustLevel { ASK_EVERY_TIME, AUTO_NOTIFY, AUTO_SILENT, AUTO_REMOTE }

/** Where a skill/driver came from. */
enum class SkillSource { BUILTIN, MARKETPLACE, USER_RECORDED }

/** Personal-data sources indexed by the memory layer. */
enum class MemorySource { SMS, WHATSAPP, GMAIL, TELEGRAM, NOTES, CALENDAR, CLIPBOARD, OCR }

/** Kinds of improvement the learner can propose. */
enum class SuggestionType { SELECTOR_UPDATE, INTENT_PATTERN, TRUST_PROMOTION }
