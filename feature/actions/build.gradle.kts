plugins {
    alias(libs.plugins.atlas.android.library)
    alias(libs.plugins.atlas.hilt)
}
android {
    namespace = "dev.sathwik.atlas.feature.actions"
}
dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(libs.snakeyaml)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.kotlinx.coroutines.test)
}
