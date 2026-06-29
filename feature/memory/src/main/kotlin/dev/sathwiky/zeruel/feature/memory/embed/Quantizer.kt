package dev.sathwiky.zeruel.feature.memory.embed

import kotlin.math.roundToInt

/** Fixed-scale INT8 (de)quantization of embeddings: byte = round(x * 127), clamped to [-127, 127]. */
object Quantizer {
    private const val SCALE = 127f

    fun quantize(v: FloatArray): ByteArray =
        ByteArray(v.size) { (v[it] * SCALE).roundToInt().coerceIn(-127, 127).toByte() }

    fun dequantize(b: ByteArray): FloatArray =
        FloatArray(b.size) { b[it].toInt() / SCALE }
}
