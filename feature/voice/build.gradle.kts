plugins {
    alias(libs.plugins.atlas.android.library)
    alias(libs.plugins.atlas.hilt)
}
android {
    namespace = "dev.sathwik.atlas.feature.voice"
}
dependencies {
    implementation(project(":core:common"))
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.vosk.android)
    testImplementation(libs.kotlinx.coroutines.test)
}
