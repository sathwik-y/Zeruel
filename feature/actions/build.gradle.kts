plugins {
    alias(libs.plugins.zeruel.android.library)
    alias(libs.plugins.zeruel.hilt)
}
android {
    namespace = "dev.sathwiky.zeruel.feature.actions"
}
dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(libs.snakeyaml)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.kotlinx.coroutines.test)
}
