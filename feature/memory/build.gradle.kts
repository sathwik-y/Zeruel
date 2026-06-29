plugins {
    alias(libs.plugins.zeruel.android.library)
    alias(libs.plugins.zeruel.hilt)
    alias(libs.plugins.kotlin.serialization)
}
android {
    namespace = "dev.sathwiky.zeruel.feature.memory"
}
dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.onnxruntime.android)
    testImplementation(libs.kotlinx.coroutines.test)
}
