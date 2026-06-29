package dev.sathwiky.zeruel

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import dev.sathwiky.zeruel.app.voice.VoiceAssistantBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class ZeruelApplication : Application() {

    @Inject lateinit var appScope: CoroutineScope
    @Inject lateinit var voiceBridge: VoiceAssistantBridge

    override fun onCreate() {
        super.onCreate()
        // Collect spoken transcripts for the whole app lifetime; the pipeline only emits while the
        // voice foreground service is running, so this is idle (suspended) until then.
        appScope.launch { voiceBridge.run() }
    }
}
