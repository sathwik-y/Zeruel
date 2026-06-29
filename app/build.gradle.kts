plugins {
    alias(libs.plugins.zeruel.android.application)
    alias(libs.plugins.zeruel.android.compose)
    alias(libs.plugins.zeruel.hilt)
}
android {
    namespace = "dev.sathwiky.zeruel"
    // Bundled model zips are already compressed — store them as-is.
    androidResources {
        noCompress += "zip"
    }
    defaultConfig {
        applicationId = "dev.sathwiky.zeruel"
        versionCode = 1
        versionName = "0.1.0"
        // Target device is the Galaxy S23 (arm64-v8a). Restricting ABIs drops the bundled
        // SQLCipher/Vosk/AICore/ONNX native libs from 4 architectures to 1 (~halves the APK).
        ndk {
            abiFilters += "arm64-v8a"
        }
    }
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = false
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
