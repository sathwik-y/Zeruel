package dev.sathwiky.zeruel

import android.app.Application
import dagger.hilt.android.HiltAndroidApp
import dev.sathwiky.zeruel.app.provision.BundledModelInstaller
import dev.sathwiky.zeruel.app.startup.SkillSeeder
import dev.sathwiky.zeruel.app.voice.VoiceAssistantBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class ZeruelApplication : Application() {

    @Inject lateinit var appScope: CoroutineScope
    @Inject lateinit var voiceBridge: VoiceAssistantBridge
    @Inject lateinit var skillSeeder: SkillSeeder
    @Inject lateinit var modelInstaller: BundledModelInstaller

    override fun onCreate() {
        super.onCreate()
        // Collect spoken transcripts for the whole app lifetime; the pipeline only emits while the
        // voice foreground service is running, so this is idle (suspended) until then.
        appScope.launch { runCatching { voiceBridge.run() } }
        // Register the built-in skills so they appear in Settings with a trust level. Guarded: this
        // is the first DB touch (loads SQLCipher + opens Room), and a failure here on an app-lifetime
        // SupervisorJob would otherwise crash the process.
        appScope.launch { runCatching { skillSeeder.seed() } }
        // Unpack the bundled voice + memory models on first launch (no manual import), then index.
        appScope.launch {
            runCatching {
                modelInstaller.installModels()
                modelInstaller.maybeIndexMemory()
            }
        }
    }
}
