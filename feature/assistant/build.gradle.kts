plugins {
    alias(libs.plugins.zeruel.android.library)
    alias(libs.plugins.zeruel.android.compose)
    alias(libs.plugins.zeruel.hilt)
}
android { namespace = "dev.sathwiky.zeruel.feature.assistant" }
dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(project(":feature:reasoning"))
    implementation(project(":feature:actions"))
    implementation(project(":feature:memory"))
    implementation(project(":feature:learner"))
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.navigation.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.ktx)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.material.icons.extended)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.kotlinx.coroutines.test)
}
