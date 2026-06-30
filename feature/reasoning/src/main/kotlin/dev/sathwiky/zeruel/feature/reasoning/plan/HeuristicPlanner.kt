package dev.sathwiky.zeruel.feature.reasoning.plan

import dev.sathwiky.zeruel.core.model.ActionStep
import dev.sathwiky.zeruel.core.model.Plan
import dev.sathwiky.zeruel.feature.reasoning.catalog.SkillInfo

/**
 * Deterministic, strictly-local fallback planner. Matches the user's text against skill display
 * names / keywords and the first action of the matched skill, then pulls out the recipient and
 * message body with forgiving natural-language rules (no neural model needed). Intentionally
 * conservative: returns null rather than guess a skill, so the
 * [dev.sathwiky.zeruel.feature.reasoning.Planner] can ask a clarifying question — but once a skill
 * is matched it tries hard to fill the params from everyday phrasing like "send a greeting msg to
 * Bhargav on whatsapp" or "whatsapp tell Bhargav that hello".
 */
object HeuristicPlanner {
    fun plan(text: String, catalog: List<SkillInfo>): Plan? {
        val lower = text.lowercase()
        val skill = catalog.firstOrNull { s ->
            lower.contains(s.skill.lowercase()) || lower.contains(s.displayName.lowercase())
        } ?: return null
        val action = skill.actions.firstOrNull() ?: return null
        val params = extractParams(text, action.params)
        return Plan(intent = text, steps = listOf(ActionStep(skill.skill, action.name, params)))
    }

    private fun extractParams(original: String, names: List<String>): Map<String, String> {
        val out = mutableMapOf<String, String>()
        if ("to" in names) recipientOf(original)?.let { out["to"] = it }
        if ("text" in names) bodyOf(original)?.let { out["text"] = it }
        return out
    }

    /**
     * The recipient is the first plausible name token that follows a trigger word ("to", a messaging
     * verb, or an app name). Skips fillers/verbs/app words so "whatsapp tell Bhargav" and "msg to
     * bhargav on whatsapp" both resolve to "Bhargav".
     */
    private fun recipientOf(text: String): String? {
        val tokens = TOKEN.findAll(text).map { it.value }.toList()
        for (i in tokens.indices) {
            if (tokens[i].lowercase() !in TRIGGERS) continue
            for (j in i + 1 until tokens.size) {
                val candidate = tokens[j]
                if (candidate.lowercase() in NON_NAMES) continue
                return candidate.replaceFirstChar(Char::uppercase)
            }
        }
        return null
    }

    /**
     * The body is whatever follows an explicit marker ("that"/"saying"/"say") or a quote; failing
     * that, a default greeting when the request is clearly a greeting. Trailing "on whatsapp" noise
     * is stripped.
     */
    private fun bodyOf(text: String): String? {
        BODY_MARKER.find(text)?.let { return clean(it.groupValues[1]) }
        QUOTED.find(text)?.let { return it.groupValues[1].trim() }
        if (GREETING_INTENT.containsMatchIn(text)) return "Hi!"
        return null
    }

    private fun clean(body: String): String = body.trim().replace(TRAILING_APP, "").trim()

    private val TOKEN = Regex("[A-Za-z][A-Za-z.]*")
    private val BODY_MARKER = Regex(
        """(?:\bthat\b|\bsaying\b|\bsay\b)\s+(.+?)(?:\s+to\s+\w+)?(?:\s+on\s+(?:whatsapp|telegram|signal|sms))?\s*$""",
        RegexOption.IGNORE_CASE,
    )
    private val QUOTED = Regex("""["'“”‘’](.+?)["'“”‘’]""")
    private val GREETING_INTENT =
        Regex("""\b(greet|greeting|greetings|wish|hello|hi|hey)\b""", RegexOption.IGNORE_CASE)
    private val TRAILING_APP = Regex("""\s+on\s+(whatsapp|telegram|signal|sms)\s*$""", RegexOption.IGNORE_CASE)

    /** Words after which a recipient name is expected. */
    private val TRIGGERS = setOf(
        "to", "message", "messaging", "msg", "text", "texting", "tell", "ping", "dm",
        "whatsapp", "telegram", "signal",
    )

    /** Tokens that are never a recipient name (fillers, messaging verbs, app names). */
    private val NON_NAMES = setOf(
        "to", "the", "a", "an", "my", "me", "you", "your", "him", "her", "them", "they", "us",
        "it", "that", "this", "on", "in", "at", "and", "or", "of", "please", "pls",
        "message", "messaging", "msg", "text", "texting", "tell", "telling", "ping", "dm",
        "send", "sending", "say", "saying", "greet", "greeting", "greetings", "wish", "wishing",
        "hi", "hello", "hey", "whatsapp", "telegram", "signal", "sms", "messages",
    )
}
