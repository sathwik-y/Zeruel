package dev.sathwiky.zeruel.feature.voice.vosk

import android.Manifest
import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.annotation.RequiresPermission
import dev.sathwiky.zeruel.feature.voice.HotwordDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.vosk.Recognizer

private const val SAMPLE_RATE = 16_000

/** Wake-word spotting via a grammar-restricted Vosk recognizer. Wake phrase: "hey zeruel". */
class VoskHotwordDetector(private val models: VoskModelProvider) : HotwordDetector {

    override suspend fun isAvailable(): Boolean = models.isInstalled()

    @SuppressLint("MissingPermission")
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    override suspend fun awaitWakeWord(): Unit = withContext(Dispatchers.IO) {
        val model = models.load() ?: return@withContext
        val grammar = "[\"hey zeruel\", \"[unk]\"]"
        val recognizer = Recognizer(model, SAMPLE_RATE.toFloat(), grammar)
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
        // The mic can be uninitialised (permission revoked, taken by a call); starting it would throw.
        if (record.state != AudioRecord.STATE_INITIALIZED) {
            runCatching { record.release() }
            runCatching { recognizer.close() }
            return@withContext
        }
        val buffer = ShortArray(minBuf)
        try {
            record.startRecording()
            while (currentCoroutineContext().isActive) {
                val n = record.read(buffer, 0, buffer.size)
                if (n < 0) break // read error (mic lost to a call) — stop rather than spin
                if (n > 0 && recognizer.acceptWaveForm(buffer, n) &&
                    recognizer.result.contains("hey zeruel")
                ) {
                    return@withContext
                }
            }
        } finally {
            runCatching { record.stop() }
            runCatching { record.release() }
            runCatching { recognizer.close() }
            // The model is cached/shared by VoskModelProvider — do not close it here.
        }
    }
}
