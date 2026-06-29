plugins {
    alias(libs.plugins.zeruel.android.library)
    alias(libs.plugins.zeruel.android.compose)
}
android {
    namespace = "dev.sathwiky.zeruel.core.designsystem"
}
dependencies {
    implementation(libs.androidx.compose.material.icons.extended)
}
