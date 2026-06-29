plugins {
    alias(libs.plugins.zeruel.android.library)
    alias(libs.plugins.zeruel.hilt)
    alias(libs.plugins.kotlin.serialization)
}
android {
    namespace = "dev.sathwiky.zeruel.feature.reasoning"
}
dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.aicore)
    testImplementation(libs.kotlinx.coroutines.test)
}
