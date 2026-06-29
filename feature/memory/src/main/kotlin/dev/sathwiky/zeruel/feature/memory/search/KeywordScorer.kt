package dev.sathwiky.zeruel.feature.memory.search

/** Term-coverage keyword relevance: fraction of distinct query terms present in the content. */
object KeywordScorer {

    fun tokenize(text: String): List<String> =
        text.lowercase()
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("")
            .split(' ')
            .filter { it.isNotEmpty() }

    /** 0.0 when the query is empty; else (distinct query terms found) / (distinct query terms). */
    fun score(query: String, content: String): Double {
        val terms = tokenize(query).toSet()
        if (terms.isEmpty()) return 0.0
        val haystack = tokenize(content).toSet()
        val hits = terms.count { it in haystack }
        return hits.toDouble() / terms.size
    }
}
