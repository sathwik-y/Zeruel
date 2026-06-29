package dev.sathwiky.zeruel.feature.memory.onnx

/** Minimal BERT-style uncased WordPiece tokenizer (greedy longest-match) for MiniLM. */
class WordPieceTokenizer(
    private val vocab: Map<String, Int>,
    private val maxLen: Int = 128,
) {
    data class Encoding(val ids: LongArray, val mask: LongArray)

    private val unk = vocab["[UNK]"] ?: 1
    private val cls = vocab["[CLS]"] ?: 2
    private val sep = vocab["[SEP]"] ?: 3

    fun encode(text: String): Encoding {
        val budget = maxLen - 2 // reserve [CLS]/[SEP]
        val pieces = ArrayList<Int>()
        for (word in basicTokenize(text)) {
            if (pieces.size >= budget) break
            for (id in wordPieces(word)) {
                if (pieces.size >= budget) break
                pieces.add(id)
            }
        }
        val ids = ArrayList<Long>(pieces.size + 2)
        ids.add(cls.toLong())
        pieces.forEach { ids.add(it.toLong()) }
        ids.add(sep.toLong())
        val arr = ids.toLongArray()
        return Encoding(arr, LongArray(arr.size) { 1L })
    }

    /** Lowercase, then split on whitespace and punctuation (punctuation is dropped). */
    private fun basicTokenize(text: String): List<String> =
        text.lowercase()
            .map { if (it.isLetterOrDigit()) it else ' ' }
            .joinToString("")
            .split(' ')
            .filter { it.isNotEmpty() }

    /** Greedy longest-match WordPiece over a single word; [UNK] if any piece is unmatched. */
    private fun wordPieces(word: String): List<Int> {
        val out = ArrayList<Int>()
        var start = 0
        while (start < word.length) {
            var end = word.length
            var matched: Int? = null
            while (start < end) {
                val sub = (if (start > 0) "##" else "") + word.substring(start, end)
                val id = vocab[sub]
                if (id != null) {
                    matched = id
                    break
                }
                end--
            }
            if (matched == null) return listOf(unk)
            out.add(matched)
            start = end
        }
        return out
    }
}
