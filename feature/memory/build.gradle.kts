plugins {
    alias(libs.plugins.atlas.android.library)
    alias(libs.plugins.atlas.hilt)
    alias(libs.plugins.kotlin.serialization)
}
android {
    namespace = "dev.sathwik.atlas.feature.memory"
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
