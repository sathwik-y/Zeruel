package dev.sathwiky.zeruel.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.feature.memory.embed.EmbeddingMath
import dev.sathwiky.zeruel.feature.memory.search.VectorRanker
import org.junit.Test

class VectorRankerTest {
    @Test fun `identical vectors score 1`() {
        val v = EmbeddingMath.l2Normalize(floatArrayOf(1f, 2f, 3f))
        assertThat(VectorRanker.semantic(v, v)).isWithin(1e-6).of(1.0)
    }

    @Test fun `opposite vectors score 0`() {
        val a = floatArrayOf(1f, 0f)
        val b = floatArrayOf(-1f, 0f)
        assertThat(VectorRanker.semantic(a, b)).isWithin(1e-6).of(0.0)
    }

    @Test fun `null embedding scores 0`() {
        assertThat(VectorRanker.semantic(floatArrayOf(1f, 0f), null)).isEqualTo(0.0)
    }
}
