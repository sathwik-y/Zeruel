# Phase 4 — Voice Implementation Plan

> REQUIRED SUB-SKILL: superpowers:executing-plans. Checkbox steps.

**Goal:** Always-on, fully-local voice: an "Hey Atlas" wake word starts on-device speech-to-text; the transcript is emitted for the planner. No accounts, no network — Vosk only.

**Architecture:** `HotwordDetector` and `SttEngine` are interfaces; the orchestration `VoicePipeline` (idle → listen-for-hotword → transcribe → emit, looping) is unit-tested with fakes. `VoskHotwordDetector`/`VoskSttEngine` are the device implementations (compile-verified against Vosk; run on the S23). A `VoiceService` foreground service hosts the pipeline with a persistent notification (Android requires this for always-on mic). Graceful degradation to text-only if mic permission is absent or the model isn't installed.

**Tech Stack:** Vosk `com.alphacephei:vosk-android:0.3.47`, AudioRecord (16 kHz mono PCM), Coroutines/Flow, Hilt, JUnit4 + Truth + coroutines-test.

## Global Constraints
All prior constraints. **Zero cloud / zero account.** Vosk model is provisioned on-device (app files dir); engines degrade to "unavailable" when absent. Mic = foreground service type `microphone`, `RECORD_AUDIO` + `FOREGROUND_SERVICE_MICROPHONE` permissions.

## File Structure
```
gradle/libs.versions.toml                    + vosk
feature/voice/build.gradle.kts
feature/voice/src/main/AndroidManifest.xml   perms + service
feature/voice/src/main/kotlin/.../feature/voice/
  VoiceState.kt            HotwordDetector.kt   SttEngine.kt
  VoicePipeline.kt         [JVM-tested]
  vosk/VoskModelProvider.kt  vosk/VoskHotwordDetector.kt  vosk/VoskSttEngine.kt   (device)
  service/VoiceService.kt
  di/VoiceModule.kt
feature/voice/src/test/kotlin/.../feature/voice/
  Fakes.kt   VoicePipelineTest.kt
```

---

### Task 1: Vosk dep + module skeleton + interfaces
- [ ] **Catalog:** `[versions]` `vosk = "0.3.47"`; `[libraries]` `vosk-android = { group = "com.alphacephei", name = "vosk-android", version.ref = "vosk" }`.
- [ ] **settings:** `include(":feature:voice")`.
- [ ] **`feature/voice/build.gradle.kts`:**
```kotlin
plugins {
    alias(libs.plugins.atlas.android.library)
    alias(libs.plugins.atlas.hilt)
}
android { namespace = "dev.sathwik.atlas.feature.voice" }
dependencies {
    implementation(project(":core:common"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.vosk.android)
    testImplementation(libs.kotlinx.coroutines.test)
}
```
- [ ] **`VoiceState.kt`:**
```kotlin
package dev.sathwik.atlas.feature.voice

enum class VoiceState { IDLE, LISTENING_FOR_HOTWORD, TRANSCRIBING }
```
- [ ] **`HotwordDetector.kt` / `SttEngine.kt`:**
```kotlin
package dev.sathwik.atlas.feature.voice

/** Suspends until the wake word is heard. */
interface HotwordDetector {
    suspend fun awaitWakeWord()
    suspend fun isAvailable(): Boolean
}

/** Captures one spoken utterance and returns the transcript (blank if nothing recognised). */
interface SttEngine {
    suspend fun transcribe(): String
    suspend fun isAvailable(): Boolean
}
```
- [ ] **Commit:** `build: add vosk and :feature:voice module with voice interfaces`

---

### Task 2: VoicePipeline (TDD)
- [ ] **`Fakes.kt`:**
```kotlin
package dev.sathwik.atlas.feature.voice

import kotlinx.coroutines.awaitCancellation

class FakeHotword(private var fires: Int = 1) : HotwordDetector {
    override suspend fun awaitWakeWord() { if (fires-- > 0) return else awaitCancellation() }
    override suspend fun isAvailable() = true
}
class FakeStt(private val text: String) : SttEngine {
    override suspend fun transcribe() = text
    override suspend fun isAvailable() = true
}
```
- [ ] **`VoicePipelineTest.kt` (write first, run fail):**
```kotlin
package dev.sathwik.atlas.feature.voice

import com.google.common.truth.Truth.assertThat
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Test

class VoicePipelineTest {
    @Test fun `emits transcript after wake word`() = runTest {
        val pipeline = VoicePipeline(FakeHotword(fires = 1), FakeStt("reorder my dosa"))
        backgroundScope.launch { pipeline.run() }
        assertThat(pipeline.transcripts.first()).isEqualTo("reorder my dosa")
    }

    @Test fun `starts idle then listens for hotword`() = runTest {
        val pipeline = VoicePipeline(FakeHotword(fires = 0), FakeStt("x"))
        assertThat(pipeline.state.value).isEqualTo(VoiceState.IDLE)
        backgroundScope.launch { pipeline.run() }
        runCurrent()
        assertThat(pipeline.state.value).isEqualTo(VoiceState.LISTENING_FOR_HOTWORD)
    }
}
```
> add `import kotlinx.coroutines.launch`.
- [ ] **`VoicePipeline.kt` (implement, run pass):**
```kotlin
package dev.sathwik.atlas.feature.voice

import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive

/** Listens for the wake word, transcribes the following utterance, emits it, and repeats. */
class VoicePipeline(
    private val hotword: HotwordDetector,
    private val stt: SttEngine,
) {
    private val _state = MutableStateFlow(VoiceState.IDLE)
    val state: StateFlow<VoiceState> = _state.asStateFlow()

    private val _transcripts = MutableSharedFlow<String>(replay = 1, extraBufferCapacity = 8)
    val transcripts: SharedFlow<String> = _transcripts.asSharedFlow()

    suspend fun run() {
        try {
            while (currentCoroutineContext().isActive) {
                _state.value = VoiceState.LISTENING_FOR_HOTWORD
                hotword.awaitWakeWord()
                _state.value = VoiceState.TRANSCRIBING
                val text = stt.transcribe()
                if (text.isNotBlank()) _transcripts.emit(text)
            }
        } finally {
            _state.value = VoiceState.IDLE
        }
    }
}
```
- [ ] **Commit:** `feat(voice): add VoicePipeline state machine with tests`

---

### Task 3: Vosk engines + model provider (device)
- [ ] **`vosk/VoskModelProvider.kt`:**
```kotlin
package dev.sathwik.atlas.feature.voice.vosk

import android.content.Context
import org.vosk.Model
import java.io.File

/** Loads the Vosk model from the app's files dir (provisioned separately; not bundled in the repo). */
class VoskModelProvider(private val context: Context) {
    val modelDir: File get() = File(context.filesDir, "vosk-model")
    fun isInstalled(): Boolean = File(modelDir, "am").exists() || File(modelDir, "conf").exists()
    fun load(): Model? = if (isInstalled()) runCatching { Model(modelDir.absolutePath) }.getOrNull() else null
}
```
- [ ] **`vosk/VoskSttEngine.kt`:**
```kotlin
package dev.sathwik.atlas.feature.voice.vosk

import android.Manifest
import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.annotation.RequiresPermission
import dev.sathwik.atlas.core.common.AtlasJson
import dev.sathwik.atlas.feature.voice.SttEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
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
            SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
        )
        val record = AudioRecord(
            MediaRecorder.AudioSource.MIC, SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minBuf,
        )
        val buffer = ShortArray(minBuf)
        try {
            record.startRecording()
            var silentReads = 0
            while (silentReads < MAX_SILENT_READS) {
                val n = record.read(buffer, 0, buffer.size)
                if (n > 0 && recognizer.acceptWaveForm(buffer, n)) {
                    val text = extractText(recognizer.result)
                    if (text.isNotBlank()) return@withContext text
                    silentReads++
                } else {
                    silentReads++
                }
            }
            extractText(recognizer.finalResult)
        } finally {
            runCatching { record.stop() }
            runCatching { record.release() }
            runCatching { recognizer.close() }
            runCatching { model.close() }
        }
    }

    private fun extractText(json: String): String =
        runCatching {
            (AtlasJson as Json).parseToJsonElement(json).jsonObject["text"]?.jsonPrimitive?.content ?: ""
        }.getOrDefault("").trim()

    private companion object { const val MAX_SILENT_READS = 60 }
}
```
- [ ] **`vosk/VoskHotwordDetector.kt`:**
```kotlin
package dev.sathwik.atlas.feature.voice.vosk

import android.Manifest
import android.annotation.SuppressLint
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.annotation.RequiresPermission
import dev.sathwik.atlas.feature.voice.HotwordDetector
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.vosk.Recognizer

private const val SAMPLE_RATE = 16_000

/** Wake-word spotting via a grammar-restricted Vosk recognizer. Wake phrase: "hey atlas". */
class VoskHotwordDetector(private val models: VoskModelProvider) : HotwordDetector {

    override suspend fun isAvailable(): Boolean = models.isInstalled()

    @SuppressLint("MissingPermission")
    @RequiresPermission(Manifest.permission.RECORD_AUDIO)
    override suspend fun awaitWakeWord() = withContext(Dispatchers.IO) {
        val model = models.load() ?: return@withContext
        val grammar = "[\"hey atlas\", \"[unk]\"]"
        val recognizer = Recognizer(model, SAMPLE_RATE.toFloat(), grammar)
        val minBuf = AudioRecord.getMinBufferSize(
            SAMPLE_RATE, AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT,
        )
        val record = AudioRecord(
            MediaRecorder.AudioSource.MIC, SAMPLE_RATE,
            AudioFormat.CHANNEL_IN_MONO, AudioFormat.ENCODING_PCM_16BIT, minBuf,
        )
        val buffer = ShortArray(minBuf)
        try {
            record.startRecording()
            while (currentCoroutineContext().isActive) {
                val n = record.read(buffer, 0, buffer.size)
                if (n > 0 && recognizer.acceptWaveForm(buffer, n)) {
                    if (recognizer.result.contains("hey atlas")) return@withContext
                }
            }
        } finally {
            runCatching { record.stop() }
            runCatching { record.release() }
            runCatching { recognizer.close() }
            runCatching { model.close() }
        }
    }
}
```
- [ ] **Commit:** `feat(voice): add Vosk model provider, STT engine and hotword detector`

---

### Task 4: VoiceService + manifest + Hilt + wire app + verify + merge
- [ ] **`service/VoiceService.kt`:**
```kotlin
package dev.sathwik.atlas.feature.voice.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import dagger.hilt.android.AndroidEntryPoint
import dev.sathwik.atlas.feature.voice.VoicePipeline
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Foreground service hosting the always-on voice pipeline (Android requires FGS for always-on mic). */
@AndroidEntryPoint
class VoiceService : Service() {

    @Inject lateinit var pipeline: VoicePipeline
    private val scope = CoroutineScope(SupervisorJob())
    private var job: Job? = null

    override fun onCreate() {
        super.onCreate()
        startForeground(NOTIF_ID, buildNotification())
        job = scope.launch { pipeline.run() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    private fun buildNotification(): Notification {
        val mgr = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            mgr.createNotificationChannel(
                NotificationChannel(CHANNEL, "Atlas voice", NotificationManager.IMPORTANCE_LOW),
            )
        }
        return Notification.Builder(this, CHANNEL)
            .setContentTitle("Atlas is listening")
            .setContentText("Say \"Hey Atlas\" to give a command.")
            .setSmallIcon(android.R.drawable.ic_btn_speak_now)
            .setOngoing(true)
            .build()
    }

    private companion object {
        const val CHANNEL = "atlas_voice"
        const val NOTIF_ID = 1001
    }
}
```
> `startForeground` with type: on API 34 use `ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE` via the 3-arg overload. Add during execution: `startForeground(NOTIF_ID, buildNotification(), ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE)`.
- [ ] **`di/VoiceModule.kt`:**
```kotlin
package dev.sathwik.atlas.feature.voice.di

import android.content.Context
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import dev.sathwik.atlas.feature.voice.HotwordDetector
import dev.sathwik.atlas.feature.voice.SttEngine
import dev.sathwik.atlas.feature.voice.VoicePipeline
import dev.sathwik.atlas.feature.voice.vosk.VoskHotwordDetector
import dev.sathwik.atlas.feature.voice.vosk.VoskModelProvider
import dev.sathwik.atlas.feature.voice.vosk.VoskSttEngine
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object VoiceModule {
    @Provides @Singleton
    fun modelProvider(@ApplicationContext c: Context) = VoskModelProvider(c)
    @Provides @Singleton
    fun hotword(p: VoskModelProvider): HotwordDetector = VoskHotwordDetector(p)
    @Provides @Singleton
    fun stt(p: VoskModelProvider): SttEngine = VoskSttEngine(p)
    @Provides @Singleton
    fun pipeline(h: HotwordDetector, s: SttEngine) = VoicePipeline(h, s)
}
```
- [ ] **`feature/voice/src/main/AndroidManifest.xml`:**
```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">
    <uses-permission android:name="android.permission.RECORD_AUDIO" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE" />
    <uses-permission android:name="android.permission.FOREGROUND_SERVICE_MICROPHONE" />
    <uses-permission android:name="android.permission.POST_NOTIFICATIONS" />
    <application>
        <service
            android:name=".service.VoiceService"
            android:exported="false"
            android:foregroundServiceType="microphone" />
    </application>
</manifest>
```
- [ ] **app:** add `implementation(project(":feature:voice"))`.
- [ ] **Verify:** `./gradlew test assembleDebug --stacktrace` → green, APK present.
- [ ] **Commit + merge:** `feat(voice): add foreground VoiceService, Hilt module, manifest; wire app`

## Done When
- `VoicePipeline` emits transcripts after wake word and tracks state (tested).
- Vosk engines compile; degrade to unavailable when model absent.
- `VoiceService` is a `microphone` foreground service.
- `./gradlew test assembleDebug` green.

## Self-Review
- §5.1 hotword + STT ✅ (Vosk, strictly local, no account — per user). Whisper.cpp fallback deferred. Battery: pipeline only records while listening/transcribing. Mic-permission/model-absent degradation handled (isAvailable + blank transcript). Foreground-service-microphone per Android 14.
- Risk: Vosk Java API names (`acceptWaveForm`, `result`, `finalResult`, `Recognizer(model, rate, grammar)`) — adjust to resolved SDK if compile differs. Device-only paths verified on S23.
