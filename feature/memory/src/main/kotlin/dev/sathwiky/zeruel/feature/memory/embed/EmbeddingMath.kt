package dev.sathwiky.zeruel.feature.memory.embed

import kotlin.math.sqrt

/** Pure-Kotlin embedding math: mean pooling, L2 normalization, cosine similarity. */
object EmbeddingMath {

    /** Mean of the token rows where [mask] == 1. Returns zeros if nothing is masked in. */
    fun meanPool(tokens: Array<FloatArray>, mask: IntArray): FloatArray {
        val dim = tokens.firstOrNull()?.size ?: 0
        val out = FloatArray(dim)
        var kept = 0
        for (i in tokens.indices) {
            if (mask.getOrElse(i) { 0 } == 0) continue
            kept++
            val row = tokens[i]
            for (d in 0 until dim) out[d] += row[d]
        }
        if (kept > 0) for (d in 0 until dim) out[d] /= kept
        return out
    }

    /** Scale [v] to unit L2 length. A zero vector is returned unchanged. */
    fun l2Normalize(v: FloatArray): FloatArray {
        var sum = 0.0
        for (x in v) sum += x.toDouble() * x
        val norm = sqrt(sum)
        if (norm == 0.0) return v.copyOf()
        return FloatArray(v.size) { (v[it] / norm).toFloat() }
    }

    /** Cosine similarity. Equals the dot product when both inputs are L2-normalized. */
    fun cosine(a: FloatArray, b: FloatArray): Float {
        val n = minOf(a.size, b.size)
        var dot = 0.0
        var na = 0.0
        var nb = 0.0
        for (i in 0 until n) {
            dot += a[i].toDouble() * b[i]
            na += a[i].toDouble() * a[i]
            nb += b[i].toDouble() * b[i]
        }
        if (na == 0.0 || nb == 0.0) return 0f
        return (dot / (sqrt(na) * sqrt(nb))).toFloat()
    }
}
