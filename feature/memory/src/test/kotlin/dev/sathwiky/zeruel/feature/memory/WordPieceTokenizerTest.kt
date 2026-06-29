package dev.sathwiky.zeruel.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.feature.memory.onnx.WordPieceTokenizer
import org.junit.Test

class WordPieceTokenizerTest {
    // ids: [PAD]=0 [UNK]=1 [CLS]=2 [SEP]=3 hello=4 world=5 play=6 ##ing=7 ##s=8 dosa=9
    private val vocab = mapOf(
        "[PAD]" to 0, "[UNK]" to 1, "[CLS]" to 2, "[SEP]" to 3,
        "hello" to 4, "world" to 5, "play" to 6, "##ing" to 7, "##s" to 8, "dosa" to 9,
    )
    private val tok = WordPieceTokenizer(vocab, maxLen = 16)

    @Test fun `wraps tokens with CLS and SEP`() {
        val e = tok.encode("hello world")
        assertThat(e.ids.toList()).containsExactly(2L, 4L, 5L, 3L).inOrder()
        assertThat(e.mask.toList()).containsExactly(1L, 1L, 1L, 1L).inOrder()
    }

    @Test fun `splits a word into greedy wordpieces`() {
        val e = tok.encode("playing")
        assertThat(e.ids.toList()).containsExactly(2L, 6L, 7L, 3L).inOrder()
    }

    @Test fun `is uncased and strips punctuation`() {
        val e = tok.encode("Hello, DOSA!")
        assertThat(e.ids.toList()).containsExactly(2L, 4L, 9L, 3L).inOrder()
    }

    @Test fun `unknown words map to UNK`() {
        val e = tok.encode("zzz")
        assertThat(e.ids.toList()).containsExactly(2L, 1L, 3L).inOrder()
    }

    @Test fun `truncates to maxLen including special tokens`() {
        val small = WordPieceTokenizer(vocab, maxLen = 3)
        val e = small.encode("hello world dosa")
        // [CLS] hello [SEP] == 3 tokens
        assertThat(e.ids.toList()).containsExactly(2L, 4L, 3L).inOrder()
    }
}
