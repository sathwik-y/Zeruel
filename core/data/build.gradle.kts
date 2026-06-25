plugins {
    alias(libs.plugins.atlas.android.library)
    alias(libs.plugins.atlas.hilt)
    alias(libs.plugins.kotlin.serialization)
}
android {
    namespace = "dev.sathwik.atlas.core.data"
}
dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.security.crypto)
    implementation(libs.sqlcipher)
    implementation(libs.androidx.sqlite.ktx)

    testImplementation(libs.kotlinx.coroutines.test)
}
