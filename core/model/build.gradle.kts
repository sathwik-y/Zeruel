plugins {
    alias(libs.plugins.zeruel.kotlin.library)
    alias(libs.plugins.kotlin.serialization)
}
dependencies {
    implementation(project(":core:common"))
    implementation(libs.kotlinx.serialization.json)
}
