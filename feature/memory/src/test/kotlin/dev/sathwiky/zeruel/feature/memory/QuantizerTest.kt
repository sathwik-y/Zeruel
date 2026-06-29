package dev.sathwiky.zeruel.feature.memory

import com.google.common.truth.Truth.assertThat
import dev.sathwiky.zeruel.feature.memory.embed.EmbeddingMath
import dev.sathwiky.zeruel.feature.memory.embed.Quantizer
import org.junit.Test

class QuantizerTest {
    @Test fun `quantize produces one byte per component`() {
        val bytes = Quantizer.quantize(floatArrayOf(0f, 0.5f, -0.5f, 1f))
        assertThat(bytes.size).isEqualTo(4)
    }

    @Test fun `round trip preserves direction within tolerance`() {
        val v = EmbeddingMath.l2Normalize(FloatArray(64) { (it % 7) - 3f })
        val back = Quantizer.dequantize(Quantizer.quantize(v))
        // cosine of original vs de-quantized stays very high
        assertThat(EmbeddingMath.cosine(v, EmbeddingMath.l2Normalize(back))).isGreaterThan(0.999f)
    }

    @Test fun `values are clamped to the signed-127 range`() {
        val bytes = Quantizer.quantize(floatArrayOf(5f, -5f))
        assertThat(bytes[0].toInt()).isEqualTo(127)
        assertThat(bytes[1].toInt()).isEqualTo(-127)
    }
}
