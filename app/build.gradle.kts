plugins {
    alias(libs.plugins.atlas.android.application)
    alias(libs.plugins.atlas.android.compose)
    alias(libs.plugins.atlas.hilt)
}
android {
    namespace = "dev.sathwik.atlas"
    defaultConfig {
        applicationId = "dev.sathwik.atlas"
        versionCode = 1
        versionName = "0.1.0"
    }
    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
}
dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(project(":core:data"))
    implementation(project(":feature:actions"))
    implementation(project(":feature:reasoning"))
    implementation(project(":feature:voice"))
    implementation(project(":feature:memory"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.navigation.compose)
}
