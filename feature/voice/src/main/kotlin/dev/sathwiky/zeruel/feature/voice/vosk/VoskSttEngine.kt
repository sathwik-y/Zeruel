package dev.sathwiky.zeruel.feature.voice.vosk

import android.Manifest
import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.annotation.RequiresPermission
import dev.sathwiky.zeruel.core.common.ZeruelJson
import dev.sathwiky.zeruel.feature.voice.SttEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.vosk.Recognizer

private const val SAMPLE_RATE = 16_000

/** On-device STT via Vosk + AudioRecord. Returns blank if the model is missing or nothing is heard. */
class VoskSttEngine(private val models: VoskModelProvider) : SttEngine {

    override suspend fun isAvailable(): Boolean = models.isInstalled()

    @SuppressLint("MissingPermission")
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    override suspend fun transcribe(): String = withContext(Dispatchers.IO) {
        val model = models.load() ?: return@withContext ""
        val recognizer = Recognizer(model, SAMPLE_RATE.toFloat())
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
        )
        val record = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO,
            AudioFormat.ENCODING_PCM_16BIT,
            minBuf,
        )
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record.release() }
            runCatching { recognizer.close() }
            return@withContext ""
        }
        val buffer = ShortArray(minBuf)
        try {
            record.startRecording()
            var reads = 0
            while (reads < MAX_READS) {
                val n = record.read(buffer, 0, buffer.size)
                if (n < 0) break // read error — don't keep looping on a dead mic
                if (n > 0 && recognizer.acceptWaveForm(buffer, n)) {
                    val text = extractText(recognizer.result)
                    if (text.isNotBlank()) return@withContext text
                }
                reads++
            }
            extractText(recognizer.finalResult)
        } finally {
            runCatching { record.stop() }
            runCatching { record.release() }
            runCatching { recognizer.close() }
            // The model is cached/shared by VoskModelProvider — do not close it here.
        }
    }

    private fun extractText(json: String): String =
        runCatching {
            ZeruelJson.parseToJsonElement(json).jsonObject["text"]?.jsonPrimitive?.content ?: ""
        }.getOrDefault("").trim()

    private companion object {
        const val MAX_READS = 200
    }
}
