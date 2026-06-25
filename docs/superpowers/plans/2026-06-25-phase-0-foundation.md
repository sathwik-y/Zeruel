# Phase 0 — Foundation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Stand up a buildable, CI-verified Android multi-module project skeleton — convention plugins, version catalog, two JVM-testable core modules with passing unit tests, a Material 3 Compose app shell that launches to a Home placeholder, and a GitHub Actions workflow that compiles a debug APK on every push.

**Architecture:** Gradle (Kotlin DSL) composite build. A `build-logic` included build defines convention plugins (`atlas.android.application`, `atlas.android.library`, `atlas.android.compose`, `atlas.kotlin.library`, `atlas.hilt`) so the ~15 feature/core modules stay DRY. Pure-Kotlin `:core:model` and `:core:common` carry the only logic in this phase and are fully unit-tested on the JVM (no device needed). `:app` wires Hilt + Compose navigation and renders a placeholder Home screen.

**Tech Stack:** Kotlin 2.0.21 (K2), AGP 8.7.3, Gradle 8.11.1, Jetpack Compose (BOM 2024.12.01) + Material 3, Hilt 2.52, Coroutines 1.9.0, Navigation-Compose 2.8.4, JUnit4 + Truth + Turbine + MockK for tests, KSP 2.0.21-1.0.28.

## Global Constraints

- **Language/UI:** Native Kotlin + Jetpack Compose only. No React Native, no Flutter. (Design D1)
- **Zero cloud:** No network calls to any LLM/cloud service anywhere in the codebase. (Design D2)
- **SDK levels:** `minSdk = 34`, `targetSdk = 35`, `compileSdk = 35`. (Design D7)
- **Namespace/appId base:** `dev.sathwik.atlas` (modules use sub-namespaces, e.g. `dev.sathwik.atlas.core.common`). Easily renamed later via the catalog/convention plugin.
- **JDK:** 21 (Temurin). `jvmTarget = "21"`, `sourceCompatibility/targetCompatibility = VERSION_21`.
- **Commits:** Many small atomic commits, conventional-commit prefixes, **no AI/Claude signature**. (Design D8)
- **Module dependency rule:** features → core; never core → feature. `:core:model` and `:core:common` must have **no Android SDK dependency** (pure `java-library`/`kotlin-jvm`).
- **Source dirs:** Kotlin under `src/main/kotlin` and `src/test/kotlin` (configured explicitly; AGP defaults to `src/main/java`).

---

## File Structure (created in this phase)

```
settings.gradle.kts                          root settings: module includes + plugin/dependency repos
build.gradle.kts                             root: declares plugins `apply false`
gradle.properties                            JVM args, AndroidX, config-cache flags
gradle/libs.versions.toml                    version catalog (single source of dependency truth)
gradle/wrapper/gradle-wrapper.properties     pins Gradle 8.11.1
gradle/wrapper/gradle-wrapper.jar            wrapper bootstrap (downloaded, binary)
gradlew  /  gradlew.bat                       wrapper scripts

build-logic/
  settings.gradle.kts                        standalone build for convention plugins
  convention/build.gradle.kts                registers the 5 plugins via gradlePlugin {}
  convention/src/main/kotlin/
    AndroidApplicationConventionPlugin.kt
    AndroidLibraryConventionPlugin.kt
    AndroidComposeConventionPlugin.kt
    KotlinLibraryConventionPlugin.kt
    HiltConventionPlugin.kt
    dev/sathwik/atlas/convention/
      KotlinAndroid.kt                        configureKotlinAndroid(...) shared helper
      ProjectExtensions.kt                    libs catalog accessor + plugin/lib helpers

core/model/
  build.gradle.kts                            applies atlas.kotlin.library
  src/main/kotlin/dev/sathwik/atlas/core/model/
    Enums.kt   Plan.kt   ActionResult.kt
  src/test/kotlin/dev/sathwik/atlas/core/model/
    PlanTest.kt

core/common/
  build.gradle.kts                            applies atlas.kotlin.library
  src/main/kotlin/dev/sathwik/atlas/core/common/
    Sha256.kt   AtlasResult.kt   DispatcherProvider.kt   AtlasClock.kt
  src/test/kotlin/dev/sathwik/atlas/core/common/
    Sha256Test.kt   AtlasResultTest.kt   AtlasClockTest.kt

core/designsystem/
  build.gradle.kts                            applies atlas.android.library + atlas.android.compose
  src/main/kotlin/dev/sathwik/atlas/core/designsystem/theme/
    Color.kt   Type.kt   Theme.kt
  src/main/AndroidManifest.xml                empty <manifest/> (library)

app/
  build.gradle.kts                            applies atlas.android.application + compose + hilt
  src/main/AndroidManifest.xml
  src/main/kotlin/dev/sathwik/atlas/
    AtlasApplication.kt   MainActivity.kt
    navigation/AtlasDestination.kt   navigation/AtlasNavHost.kt
    ui/home/HomePlaceholderScreen.kt
  src/main/res/values/strings.xml
  src/main/res/values/themes.xml
  src/main/res/mipmap-anydpi-v26/ic_launcher.xml
  src/main/res/drawable/ic_launcher_foreground.xml
  src/main/res/values/ic_launcher_background.xml

.github/workflows/ci.yml                      build + unit test + lint + upload APK artifact
README.md                                     trust-statement-first README skeleton
```

---

### Task 1: Gradle wrapper, root build, settings, version catalog

**Files:**
- Create: `gradle/wrapper/gradle-wrapper.properties`, `gradle/wrapper/gradle-wrapper.jar`, `gradlew`, `gradlew.bat`
- Create: `gradle/libs.versions.toml`, `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`

**Interfaces:**
- Produces: the `libs` version catalog (every later module references `libs.*`); the included builds `build-logic`; module include coordinates `:core:model`, `:core:common`, `:core:designsystem`, `:app`.

- [ ] **Step 1: Obtain the Gradle wrapper files.** The wrapper jar is binary and cannot be hand-written. Download the official wrapper for the pinned version:

```bash
# from repo root
mkdir -p gradle/wrapper
BASE="https://raw.githubusercontent.com/gradle/gradle/v8.11.1/gradle/wrapper"
curl -fsSL "$BASE/gradle-wrapper.jar" -o gradle/wrapper/gradle-wrapper.jar
curl -fsSL "https://raw.githubusercontent.com/gradle/gradle/v8.11.1/gradlew" -o gradlew
curl -fsSL "https://raw.githubusercontent.com/gradle/gradle/v8.11.1/gradlew.bat" -o gradlew.bat
chmod +x gradlew
```
If the download is blocked, fall back to committing only `gradle-wrapper.properties` + scripts and let `gradle/actions/setup-gradle` in CI generate the jar via `gradle wrapper` (the wrapper-validation step must then be made non-blocking for the first run). Prefer the download.

- [ ] **Step 2: Write `gradle/wrapper/gradle-wrapper.properties`:**

```properties
distributionBase=GRADLE_USER_HOME
distributionPath=wrapper/dists
distributionUrl=https\://services.gradle.org/distributions/gradle-8.11.1-bin.zip
networkTimeout=10000
validateDistributionUrl=true
zipStoreBase=GRADLE_USER_HOME
zipStorePath=wrapper/dists
```

- [ ] **Step 3: Write `gradle/libs.versions.toml`** (full catalog seeded for all of Phase 0; later phases append):

```toml
[versions]
agp = "8.7.3"
kotlin = "2.0.21"
ksp = "2.0.21-1.0.28"
coreKtx = "1.15.0"
lifecycle = "2.8.7"
activityCompose = "1.9.3"
composeBom = "2024.12.01"
navigationCompose = "2.8.4"
hilt = "2.52"
hiltNavigationCompose = "1.2.0"
coroutines = "1.9.0"
junit4 = "4.13.2"
truth = "1.4.4"
turbine = "1.2.0"
mockk = "1.13.13"

[libraries]
androidx-core-ktx = { group = "androidx.core", name = "core-ktx", version.ref = "coreKtx" }
androidx-lifecycle-runtime-ktx = { group = "androidx.lifecycle", name = "lifecycle-runtime-ktx", version.ref = "lifecycle" }
androidx-lifecycle-runtime-compose = { group = "androidx.lifecycle", name = "lifecycle-runtime-compose", version.ref = "lifecycle" }
androidx-activity-compose = { group = "androidx.activity", name = "activity-compose", version.ref = "activityCompose" }
androidx-compose-bom = { group = "androidx.compose", name = "compose-bom", version.ref = "composeBom" }
androidx-compose-ui = { group = "androidx.compose.ui", name = "ui" }
androidx-compose-ui-graphics = { group = "androidx.compose.ui", name = "ui-graphics" }
androidx-compose-ui-tooling = { group = "androidx.compose.ui", name = "ui-tooling" }
androidx-compose-ui-tooling-preview = { group = "androidx.compose.ui", name = "ui-tooling-preview" }
androidx-compose-material3 = { group = "androidx.compose.material3", name = "material3" }
androidx-compose-material-icons-extended = { group = "androidx.compose.material", name = "material-icons-extended" }
androidx-navigation-compose = { group = "androidx.navigation", name = "navigation-compose", version.ref = "navigationCompose" }
hilt-android = { group = "com.google.dagger", name = "hilt-android", version.ref = "hilt" }
hilt-compiler = { group = "com.google.dagger", name = "hilt-android-compiler", version.ref = "hilt" }
hilt-navigation-compose = { group = "androidx.hilt", name = "hilt-navigation-compose", version.ref = "hiltNavigationCompose" }
kotlinx-coroutines-core = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-core", version.ref = "coroutines" }
kotlinx-coroutines-android = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-android", version.ref = "coroutines" }
kotlinx-coroutines-test = { group = "org.jetbrains.kotlinx", name = "kotlinx-coroutines-test", version.ref = "coroutines" }
junit4 = { group = "junit", name = "junit", version.ref = "junit4" }
truth = { group = "com.google.truth", name = "truth", version.ref = "truth" }
turbine = { group = "app.cash.turbine", name = "turbine", version.ref = "turbine" }
mockk = { group = "io.mockk", name = "mockk", version.ref = "mockk" }
# plugin artifacts used inside build-logic convention plugins:
android-gradlePlugin = { group = "com.android.tools.build", name = "gradle", version.ref = "agp" }
kotlin-gradlePlugin = { group = "org.jetbrains.kotlin", name = "kotlin-gradle-plugin", version.ref = "kotlin" }
ksp-gradlePlugin = { group = "com.google.devtools.ksp", name = "com.google.devtools.ksp.gradle.plugin", version.ref = "ksp" }

[plugins]
android-application = { id = "com.android.application", version.ref = "agp" }
android-library = { id = "com.android.library", version.ref = "agp" }
kotlin-android = { id = "org.jetbrains.kotlin.android", version.ref = "kotlin" }
kotlin-jvm = { id = "org.jetbrains.kotlin.jvm", version.ref = "kotlin" }
kotlin-compose = { id = "org.jetbrains.kotlin.plugin.compose", version.ref = "kotlin" }
ksp = { id = "com.google.devtools.ksp", version.ref = "ksp" }
hilt = { id = "com.google.dagger.hilt.android", version.ref = "hilt" }

# Convention plugins (registered by build-logic):
[plugins.atlas-android-application]
id = "atlas.android.application"
[plugins.atlas-android-library]
id = "atlas.android.library"
[plugins.atlas-android-compose]
id = "atlas.android.compose"
[plugins.atlas-kotlin-library]
id = "atlas.kotlin.library"
[plugins.atlas-hilt]
id = "atlas.hilt"
```

- [ ] **Step 4: Write `settings.gradle.kts`:**

```kotlin
pluginManagement {
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Atlas"
enableFeaturePreview("TYPESAFE_PROJECT_ACCESSORS")

include(":app")
include(":core:model")
include(":core:common")
include(":core:designsystem")
```

- [ ] **Step 5: Write root `build.gradle.kts`:**

```kotlin
// Declares plugins so versions resolve once; modules opt in via convention plugins.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.android) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.kotlin.compose) apply false
    alias(libs.plugins.ksp) apply false
    alias(libs.plugins.hilt) apply false
}
```

- [ ] **Step 6: Write `gradle.properties`:**

```properties
org.gradle.jvmargs=-Xmx4g -Dfile.encoding=UTF-8 -XX:+UseParallelGC
org.gradle.parallel=true
org.gradle.caching=true
org.gradle.configuration-cache=true
android.useAndroidX=true
android.nonTransitiveRClass=true
kotlin.code.style=official
```

- [ ] **Step 7: Commit** (the build cannot run yet — convention plugins land in Task 2 — so verification is config presence only):

```bash
git add gradle gradlew gradlew.bat settings.gradle.kts build.gradle.kts gradle.properties
git commit -m "build: add gradle wrapper, version catalog, root build and settings"
```

---

### Task 2: build-logic convention plugins

**Files:**
- Create: `build-logic/settings.gradle.kts`, `build-logic/convention/build.gradle.kts`
- Create: `build-logic/convention/src/main/kotlin/dev/sathwik/atlas/convention/ProjectExtensions.kt`, `.../convention/KotlinAndroid.kt`
- Create: `build-logic/convention/src/main/kotlin/AndroidApplicationConventionPlugin.kt`, `AndroidLibraryConventionPlugin.kt`, `AndroidComposeConventionPlugin.kt`, `KotlinLibraryConventionPlugin.kt`, `HiltConventionPlugin.kt`

**Interfaces:**
- Produces plugin ids: `atlas.android.application`, `atlas.android.library`, `atlas.android.compose`, `atlas.kotlin.library`, `atlas.hilt`. Each module applies these instead of repeating AGP/Kotlin config.

- [ ] **Step 1: `build-logic/settings.gradle.kts`:**

```kotlin
dependencyResolutionManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
    versionCatalogs {
        create("libs") {
            from(files("../gradle/libs.versions.toml"))
        }
    }
}
rootProject.name = "build-logic"
include(":convention")
```

- [ ] **Step 2: `build-logic/convention/build.gradle.kts`:**

```kotlin
plugins {
    `kotlin-dsl`
}

java {
    sourceCompatibility = JavaVersion.VERSION_21
    targetCompatibility = JavaVersion.VERSION_21
}
kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_21)
    }
}

dependencies {
    compileOnly(libs.android.gradlePlugin)
    compileOnly(libs.kotlin.gradlePlugin)
    compileOnly(libs.ksp.gradlePlugin)
}

gradlePlugin {
    plugins {
        register("androidApplication") {
            id = "atlas.android.application"
            implementationClass = "AndroidApplicationConventionPlugin"
        }
        register("androidLibrary") {
            id = "atlas.android.library"
            implementationClass = "AndroidLibraryConventionPlugin"
        }
        register("androidCompose") {
            id = "atlas.android.compose"
            implementationClass = "AndroidComposeConventionPlugin"
        }
        register("kotlinLibrary") {
            id = "atlas.kotlin.library"
            implementationClass = "KotlinLibraryConventionPlugin"
        }
        register("hilt") {
            id = "atlas.hilt"
            implementationClass = "HiltConventionPlugin"
        }
    }
}
```

- [ ] **Step 3: `ProjectExtensions.kt`** (catalog accessor helper):

```kotlin
package dev.sathwik.atlas.convention

import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

internal val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")
```

- [ ] **Step 4: `KotlinAndroid.kt`** (shared Android+Kotlin config used by app & library plugins):

```kotlin
package dev.sathwik.atlas.convention

import com.android.build.api.dsl.CommonExtension
import org.gradle.api.JavaVersion
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile

internal fun Project.configureKotlinAndroid(
    commonExtension: CommonExtension<*, *, *, *, *, *>,
) {
    commonExtension.apply {
        compileSdk = 35
        defaultConfig {
            minSdk = 34
        }
        compileOptions {
            sourceCompatibility = JavaVersion.VERSION_21
            targetCompatibility = JavaVersion.VERSION_21
        }
        sourceSets.all {
            java.srcDir("src/$name/kotlin")
        }
    }
    tasks.withType(KotlinCompile::class.java).configureEach {
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_21)
            allWarningsAsErrors.set(false)
            freeCompilerArgs.add("-Xjvm-default=all")
        }
    }
}
```

- [ ] **Step 5: `KotlinLibraryConventionPlugin.kt`** (pure-JVM modules — no Android):

```kotlin
import dev.sathwik.atlas.convention.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.JavaVersion
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.jetbrains.kotlin.gradle.dsl.JvmTarget
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmProjectExtension

class KotlinLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        with(pluginManager) {
            apply("org.jetbrains.kotlin.jvm")
            apply("java-library")
        }
        extensions.configure<JavaPluginExtension> {
            sourceCompatibility = JavaVersion.VERSION_21
            targetCompatibility = JavaVersion.VERSION_21
        }
        extensions.configure<KotlinJvmProjectExtension> {
            compilerOptions.jvmTarget.set(JvmTarget.JVM_21)
        }
        dependencies {
            add("testImplementation", libs.findLibrary("junit4").get())
            add("testImplementation", libs.findLibrary("truth").get())
        }
    }
}
```

- [ ] **Step 6: `AndroidLibraryConventionPlugin.kt`:**

```kotlin
import com.android.build.gradle.LibraryExtension
import dev.sathwik.atlas.convention.configureKotlinAndroid
import dev.sathwik.atlas.convention.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        with(pluginManager) {
            apply("com.android.library")
            apply("org.jetbrains.kotlin.android")
        }
        extensions.configure<LibraryExtension> {
            configureKotlinAndroid(this)
            defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        }
        dependencies {
            add("testImplementation", libs.findLibrary("junit4").get())
            add("testImplementation", libs.findLibrary("truth").get())
        }
    }
}
```

- [ ] **Step 7: `AndroidApplicationConventionPlugin.kt`:**

```kotlin
import com.android.build.api.dsl.ApplicationExtension
import dev.sathwik.atlas.convention.configureKotlinAndroid
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        with(pluginManager) {
            apply("com.android.application")
            apply("org.jetbrains.kotlin.android")
        }
        extensions.configure<ApplicationExtension> {
            configureKotlinAndroid(this)
            defaultConfig {
                targetSdk = 35
                testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
            }
        }
    }
}
```

- [ ] **Step 8: `AndroidComposeConventionPlugin.kt`** (applied on top of app/library to add Compose):

```kotlin
import com.android.build.api.dsl.CommonExtension
import dev.sathwik.atlas.convention.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.platform

class AndroidComposeConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")
        val extension = extensions.getByName("android") as CommonExtension<*, *, *, *, *, *>
        extension.buildFeatures.compose = true
        dependencies {
            val bom = libs.findLibrary("androidx-compose-bom").get()
            add("implementation", platform(bom))
            add("androidTestImplementation", platform(bom))
            add("implementation", libs.findLibrary("androidx-compose-ui").get())
            add("implementation", libs.findLibrary("androidx-compose-ui-graphics").get())
            add("implementation", libs.findLibrary("androidx-compose-ui-tooling-preview").get())
            add("implementation", libs.findLibrary("androidx-compose-material3").get())
            add("debugImplementation", libs.findLibrary("androidx-compose-ui-tooling").get())
        }
    }
}
```
> `org.gradle.kotlin.dsl.platform` provides the `platform(...)` dependency wrapper used inside the `dependencies {}` block.

- [ ] **Step 9: `HiltConventionPlugin.kt`:**

```kotlin
import dev.sathwik.atlas.convention.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

class HiltConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        with(pluginManager) {
            apply("com.google.devtools.ksp")
            apply("com.google.dagger.hilt.android")
        }
        dependencies {
            add("implementation", libs.findLibrary("hilt-android").get())
            add("ksp", libs.findLibrary("hilt-compiler").get())
        }
    }
}
```

- [ ] **Step 10: Commit:**

```bash
git add build-logic
git commit -m "build: add convention plugins for android/kotlin/compose/hilt modules"
```

---

### Task 3: `:core:common` with TDD (the first verifiable logic)

**Files:**
- Create: `core/common/build.gradle.kts`
- Create: `core/common/src/main/kotlin/dev/sathwik/atlas/core/common/{Sha256.kt,AtlasResult.kt,DispatcherProvider.kt,AtlasClock.kt}`
- Test: `core/common/src/test/kotlin/dev/sathwik/atlas/core/common/{Sha256Test.kt,AtlasResultTest.kt,AtlasClockTest.kt}`

**Interfaces:**
- Produces: `Sha256.hashHex(String): String`; `AtlasResult<out T>` sealed (`Success(value)`, `Failure(error, cause?)`) with `map`, `fold`, `getOrNull`; `DispatcherProvider` (io/default/main) + `DefaultDispatcherProvider`; `AtlasClock` (`nowEpochMillis()`, `nowIso()`) + `SystemAtlasClock`, `FixedAtlasClock(millis)`. Consumed by ledger (Phase 1), reasoning, mcp, etc.

- [ ] **Step 1: `core/common/build.gradle.kts`:**

```kotlin
plugins {
    alias(libs.plugins.atlas.kotlin.library)
}
dependencies {
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.kotlinx.coroutines.test)
}
```

- [ ] **Step 2: Write the failing test `Sha256Test.kt`:**

```kotlin
package dev.sathwik.atlas.core.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class Sha256Test {
    @Test fun `hashHex matches known NIST vector for abc`() {
        assertThat(Sha256.hashHex("abc"))
            .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
    }

    @Test fun `hashHex of empty string is the sha256 empty digest`() {
        assertThat(Sha256.hashHex(""))
            .isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
    }

    @Test fun `hashHex is deterministic`() {
        assertThat(Sha256.hashHex("atlas")).isEqualTo(Sha256.hashHex("atlas"))
    }
}
```

- [ ] **Step 3: Run it, verify it fails:**

Run: `./gradlew :core:common:test --tests "*Sha256Test*"`
Expected: FAIL — `Sha256` unresolved reference.

- [ ] **Step 4: Implement `Sha256.kt`:**

```kotlin
package dev.sathwik.atlas.core.common

import java.security.MessageDigest

/** SHA-256 helpers used by the trust ledger's hash chain. Pure JVM, no Android deps. */
object Sha256 {
    fun hashHex(input: String): String = hashHex(input.toByteArray(Charsets.UTF_8))

    fun hashHex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString(separator = "") { byte -> "%02x".format(byte) }
}
```

- [ ] **Step 5: Run it, verify it passes:**

Run: `./gradlew :core:common:test --tests "*Sha256Test*"`
Expected: PASS (3 tests).

- [ ] **Step 6: Commit:**

```bash
git add core/common/build.gradle.kts core/common/src/main/kotlin/dev/sathwik/atlas/core/common/Sha256.kt core/common/src/test/kotlin/dev/sathwik/atlas/core/common/Sha256Test.kt
git commit -m "feat(core-common): add sha256 hex helper with NIST-vector tests"
```

- [ ] **Step 7: Write the failing test `AtlasResultTest.kt`:**

```kotlin
package dev.sathwik.atlas.core.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AtlasResultTest {
    @Test fun `map transforms success value`() {
        val r = AtlasResult.Success(2).map { it * 3 }
        assertThat((r as AtlasResult.Success).value).isEqualTo(6)
    }

    @Test fun `map leaves failure untouched`() {
        val r: AtlasResult<Int> = AtlasResult.Failure("boom")
        assertThat(r.map { it * 3 }).isInstanceOf(AtlasResult.Failure::class.java)
    }

    @Test fun `fold picks the right branch`() {
        val ok = AtlasResult.Success("x").fold(onSuccess = { "S:$it" }, onFailure = { "F:$it" })
        val no = AtlasResult.Failure("e").fold(onSuccess = { "S:$it" }, onFailure = { "F:$it" })
        assertThat(ok).isEqualTo("S:x")
        assertThat(no).isEqualTo("F:e")
    }

    @Test fun `getOrNull returns value or null`() {
        assertThat(AtlasResult.Success(5).getOrNull()).isEqualTo(5)
        assertThat(AtlasResult.Failure<Int>("e").getOrNull()).isNull()
    }
}
```

- [ ] **Step 8: Run, verify fail; then implement `AtlasResult.kt`:**

Run: `./gradlew :core:common:test --tests "*AtlasResultTest*"` → FAIL. Then:

```kotlin
package dev.sathwik.atlas.core.common

/** Domain result type. Avoids exceptions for expected failures across the action ladder. */
sealed interface AtlasResult<out T> {
    data class Success<out T>(val value: T) : AtlasResult<T>
    data class Failure(val error: String, val cause: Throwable? = null) : AtlasResult<Nothing>

    fun getOrNull(): T? = (this as? Success)?.value
}

inline fun <T, R> AtlasResult<T>.map(transform: (T) -> R): AtlasResult<R> = when (this) {
    is AtlasResult.Success -> AtlasResult.Success(transform(value))
    is AtlasResult.Failure -> this
}

inline fun <T, R> AtlasResult<T>.fold(
    onSuccess: (T) -> R,
    onFailure: (String) -> R,
): R = when (this) {
    is AtlasResult.Success -> onSuccess(value)
    is AtlasResult.Failure -> onFailure(error)
}
```
> Note: `Failure<Int>("e")` in the test calls the generic factory; since `Failure : AtlasResult<Nothing>`, write the test failure as `AtlasResult.Failure("e")` and rely on `Nothing` covariance. Adjust the test's `Failure<Int>` to `Failure` during execution if the compiler requests it.

- [ ] **Step 9: Run, verify PASS, commit:**

```bash
git add core/common/src/main/kotlin/dev/sathwik/atlas/core/common/AtlasResult.kt core/common/src/test/kotlin/dev/sathwik/atlas/core/common/AtlasResultTest.kt
git commit -m "feat(core-common): add AtlasResult sealed type with map/fold/getOrNull"
```

- [ ] **Step 10: Implement `DispatcherProvider.kt` + `AtlasClock.kt` and `AtlasClockTest.kt`:**

`DispatcherProvider.kt`:
```kotlin
package dev.sathwik.atlas.core.common

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

interface DispatcherProvider {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
    val main: CoroutineDispatcher
}

object DefaultDispatcherProvider : DispatcherProvider {
    override val io = Dispatchers.IO
    override val default = Dispatchers.Default
    override val main = Dispatchers.Main
}
```

`AtlasClock.kt`:
```kotlin
package dev.sathwik.atlas.core.common

import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

interface AtlasClock {
    fun nowEpochMillis(): Long
    fun nowIso(): String =
        DateTimeFormatter.ISO_INSTANT.format(Instant.ofEpochMilli(nowEpochMillis()).atOffset(ZoneOffset.UTC))
}

object SystemAtlasClock : AtlasClock {
    override fun nowEpochMillis(): Long = System.currentTimeMillis()
}

class FixedAtlasClock(private val fixedMillis: Long) : AtlasClock {
    override fun nowEpochMillis(): Long = fixedMillis
}
```

`AtlasClockTest.kt`:
```kotlin
package dev.sathwik.atlas.core.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AtlasClockTest {
    @Test fun `fixed clock returns the configured millis`() {
        assertThat(FixedAtlasClock(1_718_000_000_000L).nowEpochMillis()).isEqualTo(1_718_000_000_000L)
    }

    @Test fun `fixed clock formats iso instant in UTC`() {
        assertThat(FixedAtlasClock(0L).nowIso()).isEqualTo("1970-01-01T00:00:00Z")
    }
}
```

- [ ] **Step 11: Run all core:common tests, verify PASS, commit:**

Run: `./gradlew :core:common:test`
Expected: PASS (all tests).
```bash
git add core/common/src/main/kotlin/dev/sathwik/atlas/core/common/DispatcherProvider.kt core/common/src/main/kotlin/dev/sathwik/atlas/core/common/AtlasClock.kt core/common/src/test/kotlin/dev/sathwik/atlas/core/common/AtlasClockTest.kt
git commit -m "feat(core-common): add DispatcherProvider and AtlasClock abstractions"
```

---

### Task 4: `:core:model` with TDD

**Files:**
- Create: `core/model/build.gradle.kts`
- Create: `core/model/src/main/kotlin/dev/sathwik/atlas/core/model/{Enums.kt,Plan.kt,ActionResult.kt}`
- Test: `core/model/src/test/kotlin/dev/sathwik/atlas/core/model/PlanTest.kt`

**Interfaces:**
- Produces enums `TriggerType`, `Tier`, `Outcome`, `TrustLevel`, `SkillSource`, `MemorySource`, `SuggestionType`; data classes `ActionStep(skill, action, params)`, `Plan(intent, steps)` with `Plan.isMultiStep: Boolean`; sealed `ActionResult` (`Success`, `Failure`, `RequiresManual`, `Degraded`). Consumed by reasoning, actions, data, mcp.

- [ ] **Step 1: `core/model/build.gradle.kts`:**

```kotlin
plugins {
    alias(libs.plugins.atlas.kotlin.library)
}
```

- [ ] **Step 2: Write the failing test `PlanTest.kt`:**

```kotlin
package dev.sathwik.atlas.core.model

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PlanTest {
    @Test fun `single-step plan is not multi-step`() {
        val plan = Plan(
            intent = "reorder my last Swiggy dosa",
            steps = listOf(ActionStep(skill = "swiggy", action = "reorder_last", params = emptyMap())),
        )
        assertThat(plan.isMultiStep).isFalse()
        assertThat(plan.steps).hasSize(1)
    }

    @Test fun `multi-step plan is detected`() {
        val plan = Plan(
            intent = "reorder dosa and tell mom I'm late",
            steps = listOf(
                ActionStep("swiggy", "reorder_last", emptyMap()),
                ActionStep("whatsapp", "send_message", mapOf("to" to "Mom", "text" to "running late")),
            ),
        )
        assertThat(plan.isMultiStep).isTrue()
        assertThat(plan.steps[1].params["to"]).isEqualTo("Mom")
    }

    @Test fun `trust levels are ordered ask-every-time lowest`() {
        assertThat(TrustLevel.ASK_EVERY_TIME.ordinal).isEqualTo(0)
        assertThat(TrustLevel.AUTO_REMOTE.ordinal).isEqualTo(3)
    }
}
```

- [ ] **Step 3: Run, verify fail; implement `Enums.kt`:**

Run: `./gradlew :core:model:test` → FAIL. Then:
```kotlin
package dev.sathwik.atlas.core.model

enum class TriggerType { VOICE, TEXT, MCP, SCHEDULED }

enum class Tier { APPFUNCTIONS, ACCESSIBILITY, VISION }

enum class Outcome { COMPLETED, FAILED, CANCELLED, REQUIRES_MANUAL }

/** Per-action trust ladder. Ordinal order matters: ASK_EVERY_TIME is the safest default (0). */
enum class TrustLevel { ASK_EVERY_TIME, AUTO_NOTIFY, AUTO_SILENT, AUTO_REMOTE }

enum class SkillSource { BUILTIN, MARKETPLACE, USER_RECORDED }

enum class MemorySource { SMS, WHATSAPP, GMAIL, TELEGRAM, NOTES, CALENDAR, CLIPBOARD, OCR }

enum class SuggestionType { SELECTOR_UPDATE, INTENT_PATTERN, TRUST_PROMOTION }
```

- [ ] **Step 4: Implement `Plan.kt`:**

```kotlin
package dev.sathwik.atlas.core.model

/** One executable step: which skill, which action, with parameters. */
data class ActionStep(
    val skill: String,
    val action: String,
    val params: Map<String, String>,
)

/** The planner's structured output for one user intent. */
data class Plan(
    val intent: String,
    val steps: List<ActionStep>,
) {
    val isMultiStep: Boolean get() = steps.size > 1
}
```

- [ ] **Step 5: Implement `ActionResult.kt`:**

```kotlin
package dev.sathwik.atlas.core.model

/** Outcome of executing a single ActionStep via the action ladder. */
sealed interface ActionResult {
    val tier: Tier
    val durationMs: Long

    data class Success(override val tier: Tier, override val durationMs: Long, val detail: String? = null) : ActionResult
    data class Failure(override val tier: Tier, override val durationMs: Long, val error: String) : ActionResult
    data class Degraded(override val tier: Tier, override val durationMs: Long, val note: String) : ActionResult
    data class RequiresManual(override val tier: Tier, override val durationMs: Long, val reason: String) : ActionResult
}
```

- [ ] **Step 6: Run, verify PASS, commit:**

Run: `./gradlew :core:model:test`
Expected: PASS (3 tests).
```bash
git add core/model
git commit -m "feat(core-model): add domain enums, Plan/ActionStep, ActionResult with tests"
```

---

### Task 5: `:core:designsystem` (Material 3 theme)

**Files:**
- Create: `core/designsystem/build.gradle.kts`, `core/designsystem/src/main/AndroidManifest.xml`
- Create: `core/designsystem/src/main/kotlin/dev/sathwik/atlas/core/designsystem/theme/{Color.kt,Type.kt,Theme.kt}`

**Interfaces:**
- Produces `@Composable AtlasTheme(darkTheme: Boolean = isSystemInDarkTheme(), dynamicColor: Boolean = true, content: @Composable () -> Unit)`. Consumed by `:app` and every feature screen.

- [ ] **Step 1: `core/designsystem/build.gradle.kts`:**

```kotlin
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
```

- [ ] **Step 2: `core/designsystem/src/main/AndroidManifest.xml`:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest />
```

- [ ] **Step 3: `Color.kt`** (Atlas palette — deep indigo/teal, dark-first):

```kotlin
package dev.sathwik.atlas.core.designsystem.theme

import androidx.compose.ui.graphics.Color

internal val AtlasIndigo = Color(0xFF5B6CFF)
internal val AtlasIndigoDark = Color(0xFF3B4BCC)
internal val AtlasTeal = Color(0xFF22D3C5)
internal val AtlasSurfaceDark = Color(0xFF101114)
internal val AtlasSurfaceLight = Color(0xFFF7F8FB)
internal val AtlasError = Color(0xFFFF5470)
```

- [ ] **Step 4: `Type.kt`:**

```kotlin
package dev.sathwik.atlas.core.designsystem.theme

import androidx.compose.material3.Typography

val AtlasTypography = Typography()
```

- [ ] **Step 5: `Theme.kt`:**

```kotlin
package dev.sathwik.atlas.core.designsystem.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private val DarkColors = darkColorScheme(
    primary = AtlasIndigo, secondary = AtlasTeal, background = AtlasSurfaceDark,
    surface = AtlasSurfaceDark, error = AtlasError,
)
private val LightColors = lightColorScheme(
    primary = AtlasIndigoDark, secondary = AtlasTeal, background = AtlasSurfaceLight,
    surface = AtlasSurfaceLight, error = AtlasError,
)

@Composable
fun AtlasTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val ctx = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(ctx) else dynamicLightColorScheme(ctx)
        }
        darkTheme -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = colorScheme, typography = AtlasTypography, content = content)
}
```

- [ ] **Step 6: Commit:**

```bash
git add core/designsystem
git commit -m "feat(designsystem): add Material3 AtlasTheme with dark-first + dynamic color"
```

---

### Task 6: `:app` — Application, Hilt, Compose nav shell

**Files:**
- Create: `app/build.gradle.kts`, `app/src/main/AndroidManifest.xml`
- Create: `app/src/main/kotlin/dev/sathwik/atlas/{AtlasApplication.kt,MainActivity.kt}`
- Create: `app/src/main/kotlin/dev/sathwik/atlas/navigation/{AtlasDestination.kt,AtlasNavHost.kt}`
- Create: `app/src/main/kotlin/dev/sathwik/atlas/ui/home/HomePlaceholderScreen.kt`
- Create: `app/src/main/res/values/strings.xml`, `themes.xml`, launcher icon resources

**Interfaces:**
- Consumes: `AtlasTheme` from `:core:designsystem`.
- Produces: a launchable app with a single Home destination (later phases add tabs).

- [ ] **Step 1: `app/build.gradle.kts`:**

```kotlin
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
        debug { applicationIdSuffix = ".debug" }
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
}
dependencies {
    implementation(project(":core:designsystem"))
    implementation(project(":core:model"))
    implementation(project(":core:common"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.hilt.navigation.compose)
}
```

- [ ] **Step 2: `app/proguard-rules.pro`** (empty placeholder so the release block resolves):

```pro
# Atlas release rules (populated when minification is enabled in a later phase).
```

- [ ] **Step 3: `AtlasApplication.kt`:**

```kotlin
package dev.sathwik.atlas

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class AtlasApplication : Application()
```

- [ ] **Step 4: `navigation/AtlasDestination.kt`:**

```kotlin
package dev.sathwik.atlas.navigation

/** Top-level navigation destinations. Phase 0 ships only Home; later phases add the rest. */
enum class AtlasDestination(val route: String, val label: String) {
    HOME("home", "Home"),
}
```

- [ ] **Step 5: `ui/home/HomePlaceholderScreen.kt`:**

```kotlin
package dev.sathwik.atlas.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

@Composable
fun HomePlaceholderScreen(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("Atlas", style = MaterialTheme.typography.displaySmall)
        Text(
            "On-device assistant — foundation online.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
        )
    }
}
```

- [ ] **Step 6: `navigation/AtlasNavHost.kt`:**

```kotlin
package dev.sathwik.atlas.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.sathwik.atlas.ui.home.HomePlaceholderScreen

@Composable
fun AtlasNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = AtlasDestination.HOME.route) {
        composable(AtlasDestination.HOME.route) { HomePlaceholderScreen() }
    }
}
```

- [ ] **Step 7: `MainActivity.kt`:**

```kotlin
package dev.sathwik.atlas

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import dev.sathwik.atlas.core.designsystem.theme.AtlasTheme
import dev.sathwik.atlas.navigation.AtlasNavHost

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AtlasTheme {
                AtlasNavHost()
            }
        }
    }
}
```

- [ ] **Step 8: `app/src/main/res/values/strings.xml`:**

```xml
<resources>
    <string name="app_name">Atlas</string>
</resources>
```

- [ ] **Step 9: `app/src/main/res/values/themes.xml`** (splash/launch theme before Compose takes over):

```xml
<resources xmlns:tools="http://schemas.android.com/tools">
    <style name="Theme.Atlas" parent="android:Theme.Material.NoActionBar">
        <item name="android:statusBarColor">@android:color/transparent</item>
        <item name="android:windowLayoutInDisplayCutoutMode" tools:targetApi="o_mr1">shortEdges</item>
    </style>
</resources>
```

- [ ] **Step 10: Launcher icon resources.** `app/src/main/res/values/ic_launcher_background.xml`:

```xml
<?xml version="1.0" encoding="utf-8"?>
<resources>
    <color name="ic_launcher_background">#101114</color>
</resources>
```
`app/src/main/res/drawable/ic_launcher_foreground.xml`:
```xml
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp" android:height="108dp"
    android:viewportWidth="108" android:viewportHeight="108">
    <path android:fillColor="#5B6CFF"
        android:pathData="M54,30 L72,74 L62,74 L54,52 L46,74 L36,74 Z" />
</vector>
```
`app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`:
```xml
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@color/ic_launcher_background" />
    <foreground android:drawable="@drawable/ic_launcher_foreground" />
    <monochrome android:drawable="@drawable/ic_launcher_foreground" />
</adaptive-icon>
```

- [ ] **Step 11: `app/src/main/AndroidManifest.xml`:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <application
        android:name=".AtlasApplication"
        android:allowBackup="true"
        android:icon="@mipmap/ic_launcher"
        android:roundIcon="@mipmap/ic_launcher"
        android:label="@string/app_name"
        android:supportsRtl="true"
        android:theme="@style/Theme.Atlas">

        <activity
            android:name=".MainActivity"
            android:exported="true"
            android:theme="@style/Theme.Atlas">
            <intent-filter>
                <action android:name="android.intent.action.MAIN" />
                <category android:name="android.intent.category.LAUNCHER" />
            </intent-filter>
        </activity>
    </application>
</manifest>
```

- [ ] **Step 12: Commit:**

```bash
git add app
git commit -m "feat(app): add Hilt application, MainActivity, Compose nav shell with Home placeholder"
```

---

### Task 7: CI workflow — build the APK on every push

**Files:**
- Create: `.github/workflows/ci.yml`

**Interfaces:**
- Produces: an uploaded `app-debug.apk` artifact per push; the authoritative "does it compile" signal.

- [ ] **Step 1: `.github/workflows/ci.yml`:**

```yaml
name: CI

on:
  push:
  pull_request:
  workflow_dispatch:

permissions:
  contents: read

jobs:
  build:
    runs-on: ubuntu-latest
    timeout-minutes: 30
    steps:
      - name: Checkout
        uses: actions/checkout@v4

      - name: Set up JDK 21
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '21'

      - name: Validate Gradle wrapper
        uses: gradle/actions/wrapper-validation@v4

      - name: Set up Gradle
        uses: gradle/actions/setup-gradle@v4

      - name: Unit tests (JVM)
        run: ./gradlew testDebugUnitTest test --stacktrace

      - name: Lint
        run: ./gradlew lintDebug --stacktrace

      - name: Assemble debug APK
        run: ./gradlew assembleDebug --stacktrace

      - name: Upload debug APK
        uses: actions/upload-artifact@v4
        with:
          name: atlas-debug-apk
          path: app/build/outputs/apk/debug/app-debug.apk
          if-no-files-found: error

      - name: Upload test reports
        if: always()
        uses: actions/upload-artifact@v4
        with:
          name: test-reports
          path: '**/build/reports/tests/'
          if-no-files-found: ignore
```

- [ ] **Step 2: Commit:**

```bash
git add .github/workflows/ci.yml
git commit -m "ci: build, test, lint and upload debug APK on every push"
```

---

### Task 8: README skeleton (trust statement first)

**Files:**
- Create: `README.md`

- [ ] **Step 1: Write `README.md`** with the spec §13 ordering — trust statement leads:

```markdown
# Atlas — On-device Android Personal Assistant

Voice-controlled. Drives your phone across apps. **Runs fully on-device — zero bytes to the cloud.**

> ⚠️ **Trust statement (read first).** Atlas uses Android's Accessibility Service — the most
> powerful permission Android grants. It can read every screen and tap anywhere. This is required
> to drive apps that expose no API. Everything Atlas does is logged in a tamper-evident, on-device
> **trust ledger** you can audit. It is **open source**, **sideload-only**, and sends nothing
> anywhere. See [Security model](#security-model).

## What it is
A native-Kotlin Android assistant: always-on hotword + on-device STT → on-device LLM reasoning →
a three-tier action ladder (AppFunctions → Accessibility → Vision) → personal semantic memory →
and an MCP server so Claude Code / Codex / Cursor can drive your phone from your laptop. No cloud.

## Status
Under active construction. See `docs/superpowers/specs/` for the design and
`docs/superpowers/plans/` for phase plans. Built phase-by-phase; every push produces an
installable debug APK via CI (Actions tab).

## Build & run
- Open in Android Studio (Koala+), or download the latest `atlas-debug-apk` artifact from the
  Actions tab and sideload onto an Android 14+ device.
- Min Android 14 (API 34). Optimised for Galaxy S23 / Snapdragon 8 Gen 2.

## Architecture
Gradle multi-module, Hilt DI, Jetpack Compose + Material 3. See the design doc for the module map.

## Security model
Sideload-only · open source (Apache 2.0) · hash-chained trust ledger · per-action trust levels ·
Keystore-encrypted memory · payment/biometric surfaces never bypassed · no telemetry · no cloud.

## License
Apache 2.0.
```

- [ ] **Step 2: Commit:**

```bash
git add README.md
git commit -m "docs: add trust-statement-first README skeleton"
```

---

## Phase 0 Done When

- `./gradlew assembleDebug` succeeds in CI and uploads `atlas-debug-apk`.
- `./gradlew test` passes (core:common + core:model unit tests green).
- App launches on a device to the "Atlas — foundation online" Home placeholder.
- Convention plugins compile and are reused by all four modules (no duplicated AGP config).

## Self-Review (completed by author)

- **Spec coverage:** Phase 0 implements the scaffolding prerequisite for spec §4 (architecture), §6 (data model — module that will host it created as `:core:data` in Phase 1, not here), §8 (dependency stack seeded in catalog), §13 (README), and the Design doc's module map (§2) + CI (§4 verification). No Phase-0 requirement left unimplemented.
- **Placeholder scan:** The only intentional placeholder is `proguard-rules.pro` (documented as populated later) and the Home screen (explicitly a placeholder destination). No "TBD/handle edge cases" steps.
- **Type consistency:** `AtlasTheme`, `AtlasResult`, `Sha256.hashHex`, `Plan.isMultiStep`, `AtlasDestination.route`, convention plugin ids all referenced consistently across tasks. Catalog aliases (`libs.plugins.atlas.*`) match the `[plugins.*]` ids registered in `build-logic`.
- **Known execution-time fixups flagged inline:** `AtlasResult.Failure` generic usage (Task 3 Step 8 note — use `AtlasResult.Failure("e")`, relying on `Nothing` covariance).
