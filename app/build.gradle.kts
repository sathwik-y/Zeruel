import java.net.URI

plugins {
    alias(libs.plugins.zeruel.android.application)
    alias(libs.plugins.zeruel.android.compose)
    alias(libs.plugins.zeruel.hilt)
}
android {
    namespace = "dev.sathwiky.zeruel"
    // Bundled models are already compressed — store them as-is (and .task must stay uncompressed).
    androidResources {
        noCompress += "zip"
        noCompress += "task"
    }
    defaultConfig {
        applicationId = "dev.sathwiky.zeruel"
        versionCode = 3
        versionName = "0.3.0"
        // Target device is the Galaxy S23 (arm64-v8a). Restricting ABIs drops the bundled
        // SQLCipher/Vosk/AICore/ONNX native libs from 4 architectures to 1 (~halves the APK).
        ndk {
            abiFilters += "arm64-v8a"
        }
    }
    // A STABLE, checked-in signing key so every build (local + any CI runner) signs identically —
    // otherwise each build uses a fresh per-machine debug key and a sideload UPDATE fails with
    // INSTALL_FAILED_UPDATE_INCOMPATIBLE (forcing an uninstall that wipes the ledger + memory DB).
    // This is an app-identity key for a sideloaded app, NOT a rotatable secret; swap it for a
    // CI-secret release key before any wider distribution.
    signingConfigs {
        create("stable") {
            storeFile = rootProject.file("keystore/zeruel.jks")
            storePassword = "zeruelsign"
            keyAlias = "zeruel"
            keyPassword = "zeruelsign"
        }
    }
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            signingConfig = signingConfigs.getByName("stable")
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("stable")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
}
dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(project(":feature:actions"))
    implementation(project(":feature:reasoning"))
    implementation(project(":feature:voice"))
    implementation(project(":feature:memory"))
    implementation(project(":feature:mcp"))
    implementation(project(":feature:assistant"))
    implementation(project(":feature:learner"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.navigation.compose)
    testImplementation(libs.junit4)
    testImplementation(libs.truth)
    testImplementation(libs.kotlinx.coroutines.test)
}

// The on-device LLM (~0.5 GB) is too large for git, so it is fetched into assets at build time and
// gitignored. The assembled APK is self-contained; the repo stays lean. Override the source with
// -Pzeruel.llmModelUrl=... if needed. Builds without network simply ship without the model and the
// app falls back to AICore / the heuristic planner.
val llmModelUrl = providers.gradleProperty("zeruel.llmModelUrl").orElse(
    "https://huggingface.co/litert-community/Qwen2.5-0.5B-Instruct/resolve/main/" +
        "Qwen2.5-0.5B-Instruct_multi-prefill-seq_q8_ekv1280.task",
)
val llmModelOut = layout.projectDirectory.file("src/main/assets/models/llm.task").asFile
val bundleLlm = providers.gradleProperty("zeruel.bundleLlm").map { it.toBoolean() }.orElse(false)
val fetchLlmModel by tasks.registering {
    description = "Downloads the bundled on-device LLM model into assets (when -Pzeruel.bundleLlm=true)."
    val out = llmModelOut
    val url = llmModelUrl
    val enabled = bundleLlm
    outputs.file(out)
    // Skip the heavy download unless explicitly requested AND the model isn't already present.
    onlyIf { enabled.get() && (!out.exists() || out.length() < 100_000_000L) }
    doLast {
        out.parentFile.mkdirs()
        logger.lifecycle("Fetching Zeruel LLM model -> ${out.name}")
        URI(url.get()).toURL().openStream().use { input ->
            out.outputStream().use { output -> input.copyTo(output) }
        }
    }
}
tasks.matching { it.name == "mergeDebugAssets" || it.name == "mergeReleaseAssets" }.configureEach {
    dependsOn(fetchLlmModel)
}
