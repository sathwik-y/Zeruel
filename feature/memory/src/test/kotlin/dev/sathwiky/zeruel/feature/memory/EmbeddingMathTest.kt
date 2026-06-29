package dev.sathwiky.zeruel.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.feature.memory.embed.EmbeddingMath
import org.junit.Test
import kotlin.math.sqrt

class EmbeddingMathTest {
    @Test fun `meanPool averages only masked-in token rows`() {
        val tokens = arrayOf(
            floatArrayOf(1f, 1f),
            floatArrayOf(3f, 3f),
            floatArrayOf(99f, 99f), // masked out
        )
        val pooled = EmbeddingMath.meanPool(tokens, intArrayOf(1, 1, 0))
        assertThat(pooled.toList()).containsExactly(2f, 2f).inOrder()
    }

    @Test fun `l2Normalize yields unit length`() {
        val n = EmbeddingMath.l2Normalize(floatArrayOf(3f, 4f))
        assertThat(n[0]).isWithin(1e-5f).of(0.6f)
        assertThat(n[1]).isWithin(1e-5f).of(0.8f)
        val len = sqrt((n[0] * n[0] + n[1] * n[1]).toDouble())
        assertThat(len).isWithin(1e-5).of(1.0)
    }

    @Test fun `cosine is 1 for identical and 0 for orthogonal`() {
        val a = EmbeddingMath.l2Normalize(floatArrayOf(1f, 2f, 3f))
        assertThat(EmbeddingMath.cosine(a, a)).isWithin(1e-5f).of(1f)
        assertThat(EmbeddingMath.cosine(floatArrayOf(1f, 0f), floatArrayOf(0f, 1f)))
            .isWithin(1e-5f).of(0f)
    }
}
