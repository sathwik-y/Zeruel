package dev.sathwiky.zeruel.feature.reasoning.plan

import dev.sathwiky.zeruel.core.model.ActionStep
import dev.sathwiky.zeruel.core.model.Plan
import dev.sathwiky.zeruel.feature.reasoning.catalog.SkillInfo

/**
 * Deterministic, strictly-local fallback planner. Matches the user's text against skill display
 * names / keywords and the first action of the matched skill, then pulls out the recipient and
 * message body with forgiving natural-language rules (no neural model needed). Intentionally
 * conservative: returns null rather than guess — including when a skill matches but the required
 * params can't be filled — so the [dev.sathwiky.zeruel.feature.reasoning.Planner] can ask a
 * clarifying question instead of emitting a plan that is guaranteed to fail in the driver.
 */
object HeuristicPlanner {
    fun plan(text: String, catalog: List<SkillInfo>): Plan? {
        val lower = text.lowercase()
        val skill = catalog.firstOrNull { s ->
            lower.contains(s.skill.lowercase()) || lower.contains(s.displayName.lowercase())
        } ?: return null
        val action = skill.actions.firstOrNull() ?: return null
        val params = extractParams(text, action.params)
        // A plan missing a declared param would only fail later, after the user confirmed it.
        if (action.params.any { it !in params }) return null
        return Plan(intent = text, steps = listOf(ActionStep(skill.skill, action.name, params)))
    }

    private fun extractParams(original: String, names: List<String>): Map<String, String> {
        val out = mutableMapOf<String, String>()
        val recipient = if ("to" in names) recipientMatch(original) else null
        recipient?.let { out["to"] = it.value.replaceFirstChar(Char::uppercase) }
        if ("text" in names) bodyOf(original, recipient)?.let { out["text"] = it }
        return out
    }

    /**
     * The recipient is the first plausible name token that follows a trigger word ("to", a messaging
     * verb, or an app name). Skips fillers/verbs/app words so "whatsapp tell Bhargav" and "msg to
     * bhargav on whatsapp" both resolve to "Bhargav".
     */
    private fun recipientMatch(text: String): MatchResult? {
        val tokens = TOKEN.findAll(text).toList()
        for (i in tokens.indices) {
            if (tokens[i].value.lowercase() !in TRIGGERS) continue
            for (j in i + 1 until tokens.size) {
                if (tokens[j].value.lowercase() in NON_NAMES) continue
                return tokens[j]
            }
        }
        return null
    }

    /**
     * The body is, in order of preference: whatever follows an explicit marker ("that"/"saying"/
     * "say"), a properly quoted span, everything after the recipient's name, or a default greeting
     * when the request is clearly a greeting with no content of its own. App-name noise is stripped;
     * a trailing "to <name>" is only stripped when it repeats the recipient (as in "say hi to Mom"),
     * never when it is part of the message itself.
     */
    private fun bodyOf(text: String, recipient: MatchResult?): String? {
        BODY_MARKER.find(text)?.let { m ->
            clean(m.groupValues[1], recipient)?.let { return it }
        }
        QUOTED.find(text)?.let { m ->
            m.groupValues.drop(1).firstOrNull { it.isNotBlank() }?.let { return it.trim() }
        }
        recipient?.let { r ->
            clean(text.substring(r.range.last + 1), recipient = null)?.let { return it }
        }
        if (GREETING_INTENT.containsMatchIn(text)) return "Hi!"
        return null
    }

    private fun clean(body: String, recipient: MatchResult?): String? {
        var out = body.trim()
        out = out.replace(LEADING_APP, "").trim()
        out = out.replace(TRAILING_APP, "").trim()
        recipient?.let {
            out = out.replace(Regex("""\s+to\s+${Regex.escape(it.value)}\s*$""", RegexOption.IGNORE_CASE), "")
        }
        return out.trim().ifBlank { null }
    }

    private val TOKEN = Regex("[A-Za-z][A-Za-z.]*")
    private val BODY_MARKER = Regex("""(?:\bthat\b|\bsaying\b|\bsay\b)\s+(.+)$""", RegexOption.IGNORE_CASE)

    /** Proper quote pairs only — straight single quotes would match apostrophes ("it's John's"). */
    private val QUOTED = Regex(""""([^"]+)"|“([^”]+)”|‘([^’]+)’""")
    private val GREETING_INTENT =
        Regex("""\b(greet|greeting|greetings|wish|hello|hi|hey)\b""", RegexOption.IGNORE_CASE)
    private val APPS = "whatsapp|telegram|signal|sms"
    private val TRAILING_APP = Regex("""\s+(?:on|in|via)\s+(?:$APPS)\s*$""", RegexOption.IGNORE_CASE)
    private val LEADING_APP = Regex("""^\s*(?:on|in|via)\s+(?:$APPS)\b""", RegexOption.IGNORE_CASE)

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
