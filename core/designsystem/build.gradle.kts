plugins {
    alias(libs.plugins.atlas.android.library)
    alias(libs.plugins.atlas.android.compose)
}
android {
    namespace = "dev.sathwik.atlas.core.designsystem"
}
dependencies {
    implementation(libs.androidx.compose.material.icons.extended)
}
