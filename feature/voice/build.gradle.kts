plugins {
    alias(libs.plugins.zeruel.android.library)
    alias(libs.plugins.zeruel.hilt)
}
android {
    namespace = "dev.sathwiky.zeruel.feature.voice"
}
dependencies {
    implementation(project(":core:common"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.vosk.android)
    testImplementation(libs.kotlinx.coroutines.test)
}
