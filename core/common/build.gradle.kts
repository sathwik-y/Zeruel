plugins {
    alias(libs.plugins.atlas.kotlin.library)
}
dependencies {
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
}
