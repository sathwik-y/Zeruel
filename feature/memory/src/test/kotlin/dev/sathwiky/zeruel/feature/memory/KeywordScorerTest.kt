package dev.sathwiky.zeruel.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.feature.memory.search.KeywordScorer
import org.junit.Test

class KeywordScorerTest {
    @Test fun `tokenize is lowercase and punctuation-free`() {
        assertThat(KeywordScorer.tokenize("Order my Dosa!"))
            .containsExactly("order", "my", "dosa").inOrder()
    }

    @Test fun `full term coverage scores 1`() {
        assertThat(KeywordScorer.score("dosa order", "please order a dosa")).isEqualTo(1.0)
    }

    @Test fun `partial coverage is proportional`() {
        // 1 of 2 distinct query terms present
        assertThat(KeywordScorer.score("dosa pizza", "order a dosa")).isWithin(1e-9).of(0.5)
    }

    @Test fun `no overlap scores 0`() {
        assertThat(KeywordScorer.score("pizza", "order a dosa")).isEqualTo(0.0)
    }

    @Test fun `empty query scores 0`() {
        assertThat(KeywordScorer.score("", "anything")).isEqualTo(0.0)
    }
}
