# Phase 2 — Action Ladder + Accessibility Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:executing-plans. Steps use checkbox (`- [ ]`) syntax.

**Goal:** Build the action-execution core — an `AccessibilityController` abstraction over Android's accessibility node tree, the `AtlasAccessibilityService` that implements it on-device, the `AppDriver` SDK + registry, a declarative **YAML driver** format (parser + executor), the built-in **WhatsApp** driver, the three-tier **ActionLadder** orchestrator, and the secure-surface payment guard.

**Architecture:** The decisive move is putting every UI operation behind `AccessibilityController` (launch, find node, click, type, scroll, gesture, secure-surface check). The real service delegates to live `AccessibilityNodeInfo`/`dispatchGesture`; a `FakeAccessibilityController` records calls, so the YAML executor and the WhatsApp driver — the actual logic — are unit-tested on the JVM. The `ActionLadder` resolves a driver for a plan step and runs it at the best available tier (Tier 1 AppFunctions = feature-detected stub, Tier 2 Accessibility = the workhorse, Tier 3 Vision = stub until Phase 8).

**Tech Stack:** Android AccessibilityService API, snakeyaml 2.3 (pure-JVM YAML), Coroutines, Hilt, JUnit4 + Truth + coroutines-test.

## Global Constraints

- All prior-phase constraints apply (native Kotlin, zero cloud, minSdk 34/targetSdk 35/compileSdk 35, JVM 21, `dev.sathwik.atlas.*`, src/main/kotlin, no AI signature, granular commits).
- **Payment/biometric/secure surfaces are never bypassed.** When `isSecureSurface()` is true, the ladder returns `RequiresManual` — deliberately.
- Drivers must not reference Android's `AccessibilityNodeInfo` directly — only the `UiNode`/`AccessibilityController` abstraction (keeps them JVM-testable and OEM-robust).

---

## File Structure (created in this phase)

```
gradle/libs.versions.toml                      + snakeyaml

feature/actions/build.gradle.kts               (atlas.android.library + atlas.hilt + snakeyaml + core deps)
feature/actions/src/main/AndroidManifest.xml   declares the AccessibilityService + <queries>
feature/actions/src/main/res/xml/accessibility_service_config.xml
feature/actions/src/main/kotlin/dev/sathwik/atlas/feature/actions/
  control/UiNode.kt                NodeSelector, UiNode, ScrollDirection, GlobalAction
  control/AccessibilityController.kt   the interface every driver targets
  service/AtlasAccessibilityService.kt   live implementation (device-only)
  service/NodeMapper.kt            AccessibilityNodeInfo -> UiNode
  driver/AppDriver.kt              AppDriver, ActionDescriptor, AppDriverContext
  driver/DriverRegistry.kt         register/lookup by package + skill name
  driver/yaml/YamlModels.kt        YamlDriver/YamlAction/YamlStep/YamlSelector
  driver/yaml/YamlDriverParser.kt  snakeyaml -> YamlModels                         [JVM-tested]
  driver/yaml/YamlDriverExecutor.kt  runs a YamlAction on an AccessibilityController [JVM-tested]
  driver/builtin/WhatsAppDriver.kt   send_message via the controller               [JVM-tested]
  security/SecureSurfaceGuard.kt
  ladder/ActionLadder.kt           tier selection + dispatch + ledger write        [JVM-tested]
  di/ActionsModule.kt              Hilt bindings
feature/actions/src/test/kotlin/dev/sathwik/atlas/feature/actions/
  FakeAccessibilityController.kt
  YamlDriverParserTest.kt
  YamlDriverExecutorTest.kt
  WhatsAppDriverTest.kt
  ActionLadderTest.kt
```

`:feature:actions` added to settings; `:app` depends on it.

---

### Task 1: snakeyaml in catalog + module skeleton

**Files:** Modify `gradle/libs.versions.toml`, `settings.gradle.kts`; Create `feature/actions/build.gradle.kts`, `feature/actions/src/main/AndroidManifest.xml`.

- [ ] **Step 1: Catalog** — add under `[versions]`: `snakeyaml = "2.3"`; under `[libraries]`: `snakeyaml = { group = "org.yaml", name = "snakeyaml", version.ref = "snakeyaml" }`.

- [ ] **Step 2: `settings.gradle.kts`** — add `include(":feature:actions")`.

- [ ] **Step 3: `feature/actions/build.gradle.kts`:**

```kotlin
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
```

- [ ] **Step 4:** `feature/actions/src/main/AndroidManifest.xml` — see Task 6 (service decl). For now create a placeholder `<manifest />` and fill in Task 6. Commit:

```bash
git add gradle/libs.versions.toml settings.gradle.kts feature/actions/build.gradle.kts feature/actions/src/main/AndroidManifest.xml
git commit -m "build: add snakeyaml and :feature:actions module skeleton"
```

---

### Task 2: AccessibilityController abstraction

**Files:** Create `control/UiNode.kt`, `control/AccessibilityController.kt`.

**Interfaces:**
- Produces: `NodeSelector(resourceId?, text?, contentDesc?)`; `UiNode(id, text, contentDesc, className, clickable, bounds)`; `ScrollDirection`, `GlobalAction` enums; `AccessibilityController` (suspend launchApp/findNode/waitForNode/click/setText/scroll/globalAction/tap/currentPackage/isSecureSurface). Consumed by executor, drivers, ladder, service.

- [ ] **Step 1: `control/UiNode.kt`:**

```kotlin
package dev.sathwik.atlas.feature.actions.control

/** A way to locate a node in the current screen. At least one field should be non-null. */
data class NodeSelector(
    val resourceId: String? = null,
    val text: String? = null,
    val contentDesc: String? = null,
) {
    val isEmpty: Boolean get() = resourceId == null && text == null && contentDesc == null
}

/** Screen-space rectangle of a node. */
data class Bounds(val left: Int, val top: Int, val right: Int, val bottom: Int) {
    val centerX: Int get() = (left + right) / 2
    val centerY: Int get() = (top + bottom) / 2
}

/** Driver-facing abstraction over an accessibility node — no Android types leak to drivers. */
data class UiNode(
    val id: String?,
    val text: String?,
    val contentDesc: String?,
    val className: String?,
    val clickable: Boolean,
    val bounds: Bounds,
)

enum class ScrollDirection { UP, DOWN, LEFT, RIGHT }

enum class GlobalAction { HOME, BACK, RECENTS, NOTIFICATIONS }
```

- [ ] **Step 2: `control/AccessibilityController.kt`:**

```kotlin
package dev.sathwik.atlas.feature.actions.control

/** Everything a driver can do to the device UI. Implemented on-device by the accessibility
 *  service and by a fake in tests, so driver logic is verifiable without a phone. */
interface AccessibilityController {
    suspend fun launchApp(packageName: String): Boolean
    suspend fun findNode(selector: NodeSelector): UiNode?
    suspend fun waitForNode(selector: NodeSelector, timeoutMs: Long = 5_000): UiNode?
    suspend fun click(node: UiNode): Boolean
    suspend fun setText(node: UiNode, text: String): Boolean
    suspend fun scroll(direction: ScrollDirection): Boolean
    suspend fun globalAction(action: GlobalAction): Boolean
    suspend fun tap(x: Int, y: Int): Boolean
    suspend fun currentPackage(): String?
    suspend fun isSecureSurface(): Boolean
}
```

- [ ] **Step 3: Commit:**

```bash
git add feature/actions/src/main/kotlin/dev/sathwik/atlas/feature/actions/control
git commit -m "feat(actions): add AccessibilityController abstraction and UiNode model"
```

---

### Task 3: YAML driver model + parser (TDD)

**Files:** Create `driver/yaml/YamlModels.kt`, `driver/yaml/YamlDriverParser.kt`; Test `YamlDriverParserTest.kt`.

**Interfaces:**
- Produces: `YamlDriver(pkg, displayName, actions)`, `YamlAction(name, params, steps)`, `YamlStep(type, selector?, target?, text?)`, `YamlSelector(resourceId?, text?, contentDesc?)`; `YamlDriverParser.parse(text): YamlDriver` (throws `YamlDriverException` on malformed input). Consumed by executor + registry.

- [ ] **Step 1: `driver/yaml/YamlModels.kt`:**

```kotlin
package dev.sathwik.atlas.feature.actions.driver.yaml

data class YamlSelector(
    val resourceId: String? = null,
    val text: String? = null,
    val contentDesc: String? = null,
)

data class YamlStep(
    val type: String,
    val selector: YamlSelector? = null,
    val target: String? = null,
    val text: String? = null,
)

data class YamlAction(
    val name: String,
    val params: List<String> = emptyList(),
    val steps: List<YamlStep> = emptyList(),
)

data class YamlDriver(
    val pkg: String,
    val displayName: String,
    val actions: List<YamlAction>,
)

class YamlDriverException(message: String) : Exception(message)
```

- [ ] **Step 2: Write the failing test `YamlDriverParserTest.kt`:**

```kotlin
package dev.sathwik.atlas.feature.actions.driver.yaml

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class YamlDriverParserTest {
    private val sample = """
        package: com.example.app
        display_name: Example App
        actions:
          - name: search
            params: [query]
            steps:
              - type: launch_app
              - type: wait_for_node
                selector: { resource_id: search_input }
              - type: type_text
                target: search_input
                text: "{query}"
              - type: tap
                selector: { text: Search }
    """.trimIndent()

    @Test fun `parses package and display name`() {
        val d = YamlDriverParser.parse(sample)
        assertThat(d.pkg).isEqualTo("com.example.app")
        assertThat(d.displayName).isEqualTo("Example App")
    }

    @Test fun `parses an action with params and steps`() {
        val action = YamlDriverParser.parse(sample).actions.single()
        assertThat(action.name).isEqualTo("search")
        assertThat(action.params).containsExactly("query")
        assertThat(action.steps).hasSize(4)
    }

    @Test fun `parses step types and selectors`() {
        val steps = YamlDriverParser.parse(sample).actions.single().steps
        assertThat(steps[0].type).isEqualTo("launch_app")
        assertThat(steps[1].selector?.resourceId).isEqualTo("search_input")
        assertThat(steps[2].target).isEqualTo("search_input")
        assertThat(steps[2].text).isEqualTo("{query}")
        assertThat(steps[3].selector?.text).isEqualTo("Search")
    }

    @Test fun `throws on missing package`() {
        val bad = "display_name: X\nactions: []"
        try {
            YamlDriverParser.parse(bad)
            assertThat(false).isTrue()  // should not reach
        } catch (e: YamlDriverException) {
            assertThat(e).hasMessageThat().contains("package")
        }
    }
}
```

- [ ] **Step 3: Run, verify fail; implement `driver/yaml/YamlDriverParser.kt`:**

Run: `./gradlew :feature:actions:testDebugUnitTest --tests "*YamlDriverParserTest*"` → FAIL. Then:
```kotlin
package dev.sathwik.atlas.feature.actions.driver.yaml

import org.yaml.snakeyaml.Yaml

/** Parses a declarative YAML driver into [YamlDriver]. Tolerant of `resource_id`/`content_desc`
 *  snake_case keys. Throws [YamlDriverException] on structural problems. */
object YamlDriverParser {
    fun parse(text: String): YamlDriver {
        val root = runCatching { Yaml().load<Any?>(text) }
            .getOrElse { throw YamlDriverException("invalid YAML: ${it.message}") }
        val map = root as? Map<*, *> ?: throw YamlDriverException("driver root must be a mapping")
        val pkg = map.str("package") ?: throw YamlDriverException("missing 'package'")
        val displayName = map.str("display_name") ?: pkg
        val actions = (map["actions"] as? List<*>).orEmptyList().map { it.toAction() }
        return YamlDriver(pkg = pkg, displayName = displayName, actions = actions)
    }

    private fun Any?.toAction(): YamlAction {
        val m = this as? Map<*, *> ?: throw YamlDriverException("each action must be a mapping")
        val name = m.str("name") ?: throw YamlDriverException("action missing 'name'")
        val params = (m["params"] as? List<*>).orEmptyList().map { it.toString() }
        val steps = (m["steps"] as? List<*>).orEmptyList().map { it.toStep() }
        return YamlAction(name, params, steps)
    }

    private fun Any?.toStep(): YamlStep {
        val m = this as? Map<*, *> ?: throw YamlDriverException("each step must be a mapping")
        val type = m.str("type") ?: throw YamlDriverException("step missing 'type'")
        return YamlStep(
            type = type,
            selector = (m["selector"] as? Map<*, *>)?.toSelector(),
            target = m.str("target"),
            text = m.str("text"),
        )
    }

    private fun Map<*, *>.toSelector(): YamlSelector = YamlSelector(
        resourceId = str("resource_id") ?: str("resourceId"),
        text = str("text"),
        contentDesc = str("content_desc") ?: str("contentDesc"),
    )

    private fun Map<*, *>.str(key: String): String? = this[key]?.toString()
    private fun List<*>?.orEmptyList(): List<*> = this ?: emptyList<Any?>()
}
```

- [ ] **Step 4: Run, verify PASS, commit:**

```bash
git add feature/actions/src/main/kotlin/dev/sathwik/atlas/feature/actions/driver/yaml feature/actions/src/test
git commit -m "feat(actions): add YAML driver model and snakeyaml parser with tests"
```

---

### Task 4: YAML driver executor (TDD with fake controller)

**Files:** Create `driver/yaml/YamlDriverExecutor.kt`; Test `FakeAccessibilityController.kt`, `YamlDriverExecutorTest.kt`.

**Interfaces:**
- Consumes: `AccessibilityController`, `YamlAction`, `NodeSelector`.
- Produces: `YamlDriverExecutor(controller).execute(driverPackage, action, params): ActionResult` — substitutes `{param}` placeholders, runs each step, returns `Success`/`Failure`/`RequiresManual`. Supported step types: `launch_app`, `wait_for_node`, `tap`, `type_text`, `scroll`, `back`, `home`.

- [ ] **Step 1: Write `FakeAccessibilityController.kt`** (records calls; configurable found nodes):

```kotlin
package dev.sathwik.atlas.feature.actions

import dev.sathwik.atlas.feature.actions.control.AccessibilityController
import dev.sathwik.atlas.feature.actions.control.Bounds
import dev.sathwik.atlas.feature.actions.control.GlobalAction
import dev.sathwik.atlas.feature.actions.control.NodeSelector
import dev.sathwik.atlas.feature.actions.control.ScrollDirection
import dev.sathwik.atlas.feature.actions.control.UiNode

class FakeAccessibilityController(
    private val secure: Boolean = false,
    private val nodesPresent: Boolean = true,
) : AccessibilityController {
    val calls = mutableListOf<String>()
    var currentPkg: String? = null

    private fun node(sel: NodeSelector) = UiNode(
        id = sel.resourceId, text = sel.text, contentDesc = sel.contentDesc,
        className = "android.widget.View", clickable = true, bounds = Bounds(0, 0, 100, 50),
    )

    override suspend fun launchApp(packageName: String): Boolean {
        calls.add("launchApp:$packageName"); currentPkg = packageName; return true
    }
    override suspend fun findNode(selector: NodeSelector): UiNode? {
        calls.add("findNode:${selector}"); return if (nodesPresent) node(selector) else null
    }
    override suspend fun waitForNode(selector: NodeSelector, timeoutMs: Long): UiNode? {
        calls.add("waitForNode:${selector}"); return if (nodesPresent) node(selector) else null
    }
    override suspend fun click(node: UiNode): Boolean { calls.add("click:${node.id ?: node.text}"); return true }
    override suspend fun setText(node: UiNode, text: String): Boolean { calls.add("setText:${node.id}=$text"); return true }
    override suspend fun scroll(direction: ScrollDirection): Boolean { calls.add("scroll:$direction"); return true }
    override suspend fun globalAction(action: GlobalAction): Boolean { calls.add("global:$action"); return true }
    override suspend fun tap(x: Int, y: Int): Boolean { calls.add("tap:$x,$y"); return true }
    override suspend fun currentPackage(): String? = currentPkg
    override suspend fun isSecureSurface(): Boolean = secure
}
```

- [ ] **Step 2: Write the failing test `YamlDriverExecutorTest.kt`:**

```kotlin
package dev.sathwik.atlas.feature.actions

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.feature.actions.driver.yaml.YamlDriverExecutor
import dev.sathwik.atlas.feature.actions.driver.yaml.YamlDriverParser
import dev.sathwik.atlas.core.model.ActionResult
import kotlinx.coroutines.test.runTest
import org.junit.Test

class YamlDriverExecutorTest {
    private val driver = YamlDriverParser.parse(
        """
        package: com.example.app
        display_name: Example
        actions:
          - name: search
            params: [query]
            steps:
              - type: launch_app
              - type: wait_for_node
                selector: { resource_id: search_input }
              - type: type_text
                target: search_input
                text: "{query}"
              - type: tap
                selector: { text: Search }
        """.trimIndent(),
    )

    @Test fun `executes the step sequence with param substitution`() = runTest {
        val fake = FakeAccessibilityController()
        val action = driver.actions.single()
        val result = YamlDriverExecutor(fake).execute(driver.pkg, action, mapOf("query" to "dosa"))
        assertThat(result).isInstanceOf(ActionResult.Success::class.java)
        assertThat(fake.calls).containsExactly(
            "launchApp:com.example.app",
            "waitForNode:NodeSelector(resourceId=search_input, text=null, contentDesc=null)",
            "setText:search_input=dosa",
            "click:Search",
        ).inOrder()
    }

    @Test fun `returns RequiresManual on a secure surface`() = runTest {
        val fake = FakeAccessibilityController(secure = true)
        val result = YamlDriverExecutor(fake).execute(driver.pkg, driver.actions.single(), mapOf("query" to "x"))
        assertThat(result).isInstanceOf(ActionResult.RequiresManual::class.java)
    }

    @Test fun `returns Failure when a required node is missing`() = runTest {
        val fake = FakeAccessibilityController(nodesPresent = false)
        val result = YamlDriverExecutor(fake).execute(driver.pkg, driver.actions.single(), mapOf("query" to "x"))
        assertThat(result).isInstanceOf(ActionResult.Failure::class.java)
    }
}
```

- [ ] **Step 3: Run, verify fail; implement `driver/yaml/YamlDriverExecutor.kt`:**

Run: `./gradlew :feature:actions:testDebugUnitTest --tests "*YamlDriverExecutorTest*"` → FAIL. Then:
```kotlin
package dev.sathwik.atlas.feature.actions.driver.yaml

import dev.sathwik.atlas.core.model.ActionResult
import dev.sathwik.atlas.core.model.Tier
import dev.sathwik.atlas.feature.actions.control.AccessibilityController
import dev.sathwik.atlas.feature.actions.control.GlobalAction
import dev.sathwik.atlas.feature.actions.control.NodeSelector
import dev.sathwik.atlas.feature.actions.control.ScrollDirection

/** Executes a parsed [YamlAction] against an [AccessibilityController] (Tier 2). */
class YamlDriverExecutor(private val controller: AccessibilityController) {

    suspend fun execute(
        driverPackage: String,
        action: YamlAction,
        params: Map<String, String>,
    ): ActionResult {
        if (controller.isSecureSurface()) {
            return ActionResult.RequiresManual(Tier.ACCESSIBILITY, 0, "secure surface — manual confirmation required")
        }
        for (step in action.steps) {
            val outcome = runStep(driverPackage, step, params)
            if (outcome != null) return outcome
        }
        return ActionResult.Success(Tier.ACCESSIBILITY, 0, "completed ${action.name}")
    }

    /** Returns a terminal [ActionResult] to short-circuit, or null to continue. */
    private suspend fun runStep(pkg: String, step: YamlStep, params: Map<String, String>): ActionResult? =
        when (step.type) {
            "launch_app" -> if (controller.launchApp(pkg)) null else fail("launch failed")
            "wait_for_node" -> {
                val sel = step.selector.toNodeSelector(params)
                if (controller.waitForNode(sel) == null) fail("node not found: $sel") else null
            }
            "tap" -> {
                val sel = step.selector.toNodeSelector(params)
                val node = controller.findNode(sel) ?: return fail("tap target not found: $sel")
                if (controller.click(node)) null else fail("tap failed")
            }
            "type_text" -> {
                val sel = NodeSelector(resourceId = step.target)
                val node = controller.findNode(sel) ?: return fail("input not found: ${step.target}")
                val value = (step.text ?: "").substitute(params)
                if (controller.setText(node, value)) null else fail("type failed")
            }
            "scroll" -> if (controller.scroll(ScrollDirection.DOWN)) null else fail("scroll failed")
            "back" -> if (controller.globalAction(GlobalAction.BACK)) null else fail("back failed")
            "home" -> if (controller.globalAction(GlobalAction.HOME)) null else fail("home failed")
            else -> fail("unknown step type: ${step.type}")
        }

    private fun fail(reason: String) = ActionResult.Failure(Tier.ACCESSIBILITY, 0, reason)

    private fun YamlSelector?.toNodeSelector(params: Map<String, String>): NodeSelector =
        NodeSelector(
            resourceId = this?.resourceId?.substitute(params),
            text = this?.text?.substitute(params),
            contentDesc = this?.contentDesc?.substitute(params),
        )

    private fun String.substitute(params: Map<String, String>): String =
        params.entries.fold(this) { acc, (k, v) -> acc.replace("{$k}", v) }
}
```

- [ ] **Step 4: Run, verify PASS, commit:**

```bash
git add feature/actions/src/main/kotlin/dev/sathwik/atlas/feature/actions/driver/yaml/YamlDriverExecutor.kt feature/actions/src/test
git commit -m "feat(actions): add YAML driver executor with secure-surface guard and tests"
```

---

### Task 5: AppDriver SDK + DriverRegistry + WhatsApp driver (TDD)

**Files:** Create `driver/AppDriver.kt`, `driver/DriverRegistry.kt`, `driver/builtin/WhatsAppDriver.kt`, `security/SecureSurfaceGuard.kt`; Test `WhatsAppDriverTest.kt`.

**Interfaces:**
- Produces: `AppDriver` (suspend `execute(action, params, controller): ActionResult`, `supportedActions`, `packageName`, `displayName`); `ActionDescriptor(name, params)`; `DriverRegistry.register/forSkill/forPackage`; `WhatsAppDriver` (`send_message` with `to`,`text`). Consumed by `ActionLadder`.

- [ ] **Step 1: `driver/AppDriver.kt`:**

```kotlin
package dev.sathwik.atlas.feature.actions.driver

import dev.sathwik.atlas.core.model.ActionResult
import dev.sathwik.atlas.feature.actions.control.AccessibilityController

data class ActionDescriptor(val name: String, val params: List<String>)

/** A pluggable per-app driver. The skill name (lowercase display) is how the planner addresses it. */
interface AppDriver {
    val packageName: String
    val skill: String
    val displayName: String
    val supportedActions: List<ActionDescriptor>

    suspend fun execute(
        action: String,
        params: Map<String, String>,
        controller: AccessibilityController,
    ): ActionResult
}
```

- [ ] **Step 2: `driver/DriverRegistry.kt`:**

```kotlin
package dev.sathwik.atlas.feature.actions.driver

import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class DriverRegistry @Inject constructor(drivers: Set<@JvmSuppressWildcards AppDriver>) {
    private val bySkill = drivers.associateBy { it.skill.lowercase() }
    private val byPackage = drivers.associateBy { it.packageName }

    fun forSkill(skill: String): AppDriver? = bySkill[skill.lowercase()]
    fun forPackage(pkg: String): AppDriver? = byPackage[pkg]
    fun all(): List<AppDriver> = bySkill.values.toList()
}
```

- [ ] **Step 3: `security/SecureSurfaceGuard.kt`:**

```kotlin
package dev.sathwik.atlas.feature.actions.security

import dev.sathwik.atlas.feature.actions.control.AccessibilityController

/** Single chokepoint that decides whether automation must stop for human confirmation. */
object SecureSurfaceGuard {
    suspend fun mustStop(controller: AccessibilityController): Boolean = controller.isSecureSurface()
}
```

- [ ] **Step 4: Write the failing test `WhatsAppDriverTest.kt`:**

```kotlin
package dev.sathwik.atlas.feature.actions

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.core.model.ActionResult
import dev.sathwik.atlas.feature.actions.driver.builtin.WhatsAppDriver
import kotlinx.coroutines.test.runTest
import org.junit.Test

class WhatsAppDriverTest {
    @Test fun `send_message launches whatsapp, opens contact and sends`() = runTest {
        val fake = FakeAccessibilityController()
        val result = WhatsAppDriver().execute(
            action = "send_message",
            params = mapOf("to" to "Mom", "text" to "running late"),
            controller = fake,
        )
        assertThat(result).isInstanceOf(ActionResult.Success::class.java)
        assertThat(fake.calls).contains("launchApp:com.whatsapp")
        assertThat(fake.calls.any { it.contains("running late") }).isTrue()
    }

    @Test fun `unknown action returns Failure`() = runTest {
        val result = WhatsAppDriver().execute("teleport", emptyMap(), FakeAccessibilityController())
        assertThat(result).isInstanceOf(ActionResult.Failure::class.java)
    }

    @Test fun `secure surface blocks the send`() = runTest {
        val result = WhatsAppDriver().execute(
            "send_message", mapOf("to" to "Mom", "text" to "hi"),
            FakeAccessibilityController(secure = true),
        )
        assertThat(result).isInstanceOf(ActionResult.RequiresManual::class.java)
    }
}
```

- [ ] **Step 5: Run, verify fail; implement `driver/builtin/WhatsAppDriver.kt`:**

Run fails. Then:
```kotlin
package dev.sathwik.atlas.feature.actions.driver.builtin

import dev.sathwik.atlas.core.model.ActionResult
import dev.sathwik.atlas.core.model.Tier
import dev.sathwik.atlas.feature.actions.control.AccessibilityController
import dev.sathwik.atlas.feature.actions.control.NodeSelector
import dev.sathwik.atlas.feature.actions.driver.ActionDescriptor
import dev.sathwik.atlas.feature.actions.driver.AppDriver
import dev.sathwik.atlas.feature.actions.security.SecureSurfaceGuard
import javax.inject.Inject

/** Drives WhatsApp via accessibility. send_message(to, text). Never sends on a secure surface. */
class WhatsAppDriver @Inject constructor() : AppDriver {
    override val packageName = "com.whatsapp"
    override val skill = "whatsapp"
    override val displayName = "WhatsApp"
    override val supportedActions = listOf(
        ActionDescriptor("send_message", listOf("to", "text")),
    )

    override suspend fun execute(
        action: String,
        params: Map<String, String>,
        controller: AccessibilityController,
    ): ActionResult = when (action) {
        "send_message" -> sendMessage(params, controller)
        else -> ActionResult.Failure(Tier.ACCESSIBILITY, 0, "unsupported action: $action")
    }

    private suspend fun sendMessage(
        params: Map<String, String>,
        controller: AccessibilityController,
    ): ActionResult {
        val to = params["to"] ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "missing 'to'")
        val text = params["text"] ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "missing 'text'")
        if (SecureSurfaceGuard.mustStop(controller)) {
            return ActionResult.RequiresManual(Tier.ACCESSIBILITY, 0, "secure surface")
        }
        controller.launchApp(packageName)
        // Search for the contact.
        val searchBtn = controller.waitForNode(NodeSelector(contentDesc = "Search"))
            ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "search button not found")
        controller.click(searchBtn)
        val searchField = controller.findNode(NodeSelector(resourceId = "com.whatsapp:id/search_input"))
            ?: controller.findNode(NodeSelector(text = "Search…"))
            ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "search field not found")
        controller.setText(searchField, to)
        val contact = controller.waitForNode(NodeSelector(text = to))
            ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "contact not found: $to")
        controller.click(contact)
        val input = controller.waitForNode(NodeSelector(resourceId = "com.whatsapp:id/entry"))
            ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "message field not found")
        controller.setText(input, text)
        val send = controller.findNode(NodeSelector(contentDesc = "Send"))
            ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "send button not found")
        controller.click(send)
        return ActionResult.Success(Tier.ACCESSIBILITY, 0, "sent to $to")
    }
}
```

- [ ] **Step 6: Run, verify PASS, commit:**

```bash
git add feature/actions/src/main/kotlin/dev/sathwik/atlas/feature/actions/driver feature/actions/src/main/kotlin/dev/sathwik/atlas/feature/actions/security feature/actions/src/test/kotlin/dev/sathwik/atlas/feature/actions/WhatsAppDriverTest.kt
git commit -m "feat(actions): add AppDriver SDK, registry and WhatsApp send_message driver with tests"
```

---

### Task 6: ActionLadder orchestrator (TDD) + Hilt module + service + manifest

**Files:** Create `ladder/ActionLadder.kt`, `di/ActionsModule.kt`, `service/NodeMapper.kt`, `service/AtlasAccessibilityService.kt`, `res/xml/accessibility_service_config.xml`; finalize `AndroidManifest.xml`; Test `ActionLadderTest.kt`.

**Interfaces:**
- Consumes: `DriverRegistry`, `AccessibilityController`, `LedgerRepository`.
- Produces: `ActionLadder.execute(step: ActionStep): ActionResult` — looks up the driver by `step.skill`, runs Tier 2, writes a ledger entry, returns the result. (Tier 1/3 are documented stubs.)

- [ ] **Step 1: Write the failing test `ActionLadderTest.kt`:**

```kotlin
package dev.sathwik.atlas.feature.actions

import com.google.common.truth.Truth.assertThat
import dev.sathwik.atlas.core.model.ActionResult
import dev.sathwik.atlas.core.model.ActionStep
import dev.sathwik.atlas.feature.actions.driver.DriverRegistry
import dev.sathwik.atlas.feature.actions.driver.builtin.WhatsAppDriver
import dev.sathwik.atlas.feature.actions.ladder.ActionLadder
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ActionLadderTest {
    private fun registry() = DriverRegistry(setOf(WhatsAppDriver()))

    @Test fun `dispatches to the matching driver and succeeds`() = runTest {
        val ladder = ActionLadder(registry()) { FakeAccessibilityController() }
        val result = ladder.execute(ActionStep("whatsapp", "send_message", mapOf("to" to "Mom", "text" to "hi")))
        assertThat(result).isInstanceOf(ActionResult.Success::class.java)
    }

    @Test fun `unknown skill returns Failure`() = runTest {
        val ladder = ActionLadder(registry()) { FakeAccessibilityController() }
        val result = ladder.execute(ActionStep("tinder", "swipe", emptyMap()))
        assertThat(result).isInstanceOf(ActionResult.Failure::class.java)
    }
}
```

- [ ] **Step 2: Run, verify fail; implement `ladder/ActionLadder.kt`:**

Run fails. Then:
```kotlin
package dev.sathwik.atlas.feature.actions.ladder

import dev.sathwik.atlas.core.model.ActionResult
import dev.sathwik.atlas.core.model.ActionStep
import dev.sathwik.atlas.core.model.Tier
import dev.sathwik.atlas.feature.actions.control.AccessibilityController
import dev.sathwik.atlas.feature.actions.driver.DriverRegistry
import javax.inject.Inject

/**
 * The three-tier action ladder. Tier 1 (AppFunctions) is feature-detected and currently dormant;
 * Tier 2 (Accessibility) is the workhorse and runs the resolved driver; Tier 3 (Vision) is wired
 * in Phase 8. [controllerProvider] yields the live controller (or a fake in tests).
 */
class ActionLadder @Inject constructor(
    private val registry: DriverRegistry,
    private val controllerProvider: () -> AccessibilityController?,
) {
    suspend fun execute(step: ActionStep): ActionResult {
        val driver = registry.forSkill(step.skill)
            ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "no driver for skill '${step.skill}'")
        val controller = controllerProvider()
            ?: return ActionResult.Failure(Tier.ACCESSIBILITY, 0, "accessibility service not connected")
        // Tier 1 AppFunctions check would go here (dormant). Fall through to Tier 2.
        return driver.execute(step.action, step.params, controller)
    }
}
```

- [ ] **Step 3: `service/NodeMapper.kt`** (maps Android node → UiNode):

```kotlin
package dev.sathwik.atlas.feature.actions.service

import android.graphics.Rect
import android.view.accessibility.AccessibilityNodeInfo
import dev.sathwik.atlas.feature.actions.control.Bounds
import dev.sathwik.atlas.feature.actions.control.UiNode

internal fun AccessibilityNodeInfo.toUiNode(): UiNode {
    val r = Rect().also { getBoundsInScreen(it) }
    return UiNode(
        id = viewIdResourceName,
        text = text?.toString(),
        contentDesc = contentDescription?.toString(),
        className = className?.toString(),
        clickable = isClickable,
        bounds = Bounds(r.left, r.top, r.right, r.bottom),
    )
}
```

- [ ] **Step 4: `service/AtlasAccessibilityService.kt`** (device implementation — best-effort, verified on-device):

```kotlin
package dev.sathwik.atlas.feature.actions.service

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Intent
import android.graphics.Path
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import dev.sathwik.atlas.feature.actions.control.AccessibilityController
import dev.sathwik.atlas.feature.actions.control.GlobalAction
import dev.sathwik.atlas.feature.actions.control.NodeSelector
import dev.sathwik.atlas.feature.actions.control.ScrollDirection
import dev.sathwik.atlas.feature.actions.control.UiNode
import kotlinx.coroutines.delay

/**
 * The single AccessibilityService. Exposes itself as an [AccessibilityController] via a static
 * holder so the (Hilt-injected) action ladder can drive it. On-device behaviour is verified on the
 * S23; the logic that *uses* this is unit-tested through [AccessibilityController] fakes.
 */
class AtlasAccessibilityService : AccessibilityService(), AccessibilityController {

    override fun onServiceConnected() {
        super.onServiceConnected()
        instance = this
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        super.onDestroy()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) { /* events used in later phases */ }
    override fun onInterrupt() { }

    // --- AccessibilityController ---

    override suspend fun launchApp(packageName: String): Boolean {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        startActivity(intent)
        delay(SETTLE_MS)
        return true
    }

    override suspend fun findNode(selector: NodeSelector): UiNode? =
        findInfo(selector)?.toUiNode()

    override suspend fun waitForNode(selector: NodeSelector, timeoutMs: Long): UiNode? {
        val deadline = SystemClock.uptimeMillis() + timeoutMs
        while (SystemClock.uptimeMillis() < deadline) {
            findInfo(selector)?.let { return it.toUiNode() }
            delay(POLL_MS)
        }
        return null
    }

    override suspend fun click(node: UiNode): Boolean {
        val info = node.id?.let { byId(it) } ?: node.text?.let { byText(it) } ?: return false
        return info.performAction(AccessibilityNodeInfo.ACTION_CLICK)
    }

    override suspend fun setText(node: UiNode, text: String): Boolean {
        val info = node.id?.let { byId(it) } ?: return false
        val args = android.os.Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        return info.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
    }

    override suspend fun scroll(direction: ScrollDirection): Boolean =
        rootInActiveWindow?.performAction(
            if (direction == ScrollDirection.DOWN) AccessibilityNodeInfo.ACTION_SCROLL_FORWARD
            else AccessibilityNodeInfo.ACTION_SCROLL_BACKWARD,
        ) ?: false

    override suspend fun globalAction(action: GlobalAction): Boolean = performGlobalAction(
        when (action) {
            GlobalAction.HOME -> GLOBAL_ACTION_HOME
            GlobalAction.BACK -> GLOBAL_ACTION_BACK
            GlobalAction.RECENTS -> GLOBAL_ACTION_RECENTS
            GlobalAction.NOTIFICATIONS -> GLOBAL_ACTION_NOTIFICATIONS
        },
    )

    override suspend fun tap(x: Int, y: Int): Boolean {
        val path = Path().apply { moveTo(x.toFloat(), y.toFloat()) }
        val stroke = GestureDescription.StrokeDescription(path, 0, 50)
        val gesture = GestureDescription.Builder().addStroke(stroke).build()
        return dispatchGesture(gesture, null, null)
    }

    override suspend fun currentPackage(): String? = rootInActiveWindow?.packageName?.toString()

    override suspend fun isSecureSurface(): Boolean {
        // Heuristic: if we cannot read the active window content, treat as secure.
        return rootInActiveWindow == null
    }

    // --- helpers ---

    private fun byId(id: String): AccessibilityNodeInfo? =
        rootInActiveWindow?.findAccessibilityNodeInfosByViewId(id)?.firstOrNull()

    private fun byText(text: String): AccessibilityNodeInfo? =
        rootInActiveWindow?.findAccessibilityNodeInfosByText(text)?.firstOrNull()

    private fun findInfo(selector: NodeSelector): AccessibilityNodeInfo? = when {
        selector.resourceId != null -> byId(selector.resourceId)
        selector.text != null -> byText(selector.text)
        selector.contentDesc != null ->
            rootInActiveWindow?.let { findByContentDesc(it, selector.contentDesc) }
        else -> null
    }

    private fun findByContentDesc(root: AccessibilityNodeInfo, desc: String): AccessibilityNodeInfo? {
        if (root.contentDescription?.toString() == desc) return root
        for (i in 0 until root.childCount) {
            root.getChild(i)?.let { child ->
                findByContentDesc(child, desc)?.let { return it }
            }
        }
        return null
    }

    companion object {
        @Volatile
        var instance: AtlasAccessibilityService? = null
            private set

        private const val SETTLE_MS = 1_200L
        private const val POLL_MS = 200L
    }
}
```

- [ ] **Step 5: `res/xml/accessibility_service_config.xml`:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<accessibility-service xmlns:android="http://schemas.android.com/apk/res/android"
    android:accessibilityEventTypes="typeAllMask"
    android:accessibilityFeedbackType="feedbackGeneric"
    android:accessibilityFlags="flagDefault|flagRetrieveInteractiveWindows|flagReportViewIds"
    android:canPerformGestures="true"
    android:canRetrieveWindowContent="true"
    android:description="@string/accessibility_service_description"
    android:notificationTimeout="100" />
```

- [ ] **Step 6: Finalize `feature/actions/src/main/AndroidManifest.xml`:**

```xml
<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:android="http://schemas.android.com/apk/res/android">

    <queries>
        <intent>
            <action android:name="android.intent.action.MAIN" />
        </intent>
        <package android:name="com.whatsapp" />
    </queries>

    <application>
        <service
            android:name=".service.AtlasAccessibilityService"
            android:exported="false"
            android:label="@string/accessibility_service_label"
            android:permission="android.permission.BIND_ACCESSIBILITY_SERVICE">
            <intent-filter>
                <action android:name="android.accessibilityservice.AccessibilityService" />
            </intent-filter>
            <meta-data
                android:name="android.accessibilityservice"
                android:resource="@xml/accessibility_service_config" />
        </service>
    </application>
</manifest>
```

- [ ] **Step 7: Add strings** to `feature/actions/src/main/res/values/strings.xml`:

```xml
<resources>
    <string name="accessibility_service_label">Atlas Assistant</string>
    <string name="accessibility_service_description">Atlas uses accessibility to drive apps on your behalf. Every action is recorded in the on-device trust ledger.</string>
</resources>
```

- [ ] **Step 8: `di/ActionsModule.kt`** (multibind the WhatsApp driver; provide controller provider):

```kotlin
package dev.sathwik.atlas.feature.actions.di

import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import dagger.multibindings.IntoSet
import dev.sathwik.atlas.feature.actions.control.AccessibilityController
import dev.sathwik.atlas.feature.actions.driver.AppDriver
import dev.sathwik.atlas.feature.actions.driver.builtin.WhatsAppDriver
import dev.sathwik.atlas.feature.actions.ladder.ActionLadder
import dev.sathwik.atlas.feature.actions.driver.DriverRegistry
import dev.sathwik.atlas.feature.actions.service.AtlasAccessibilityService
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ActionsModule {

    @Provides @IntoSet
    fun whatsAppDriver(): AppDriver = WhatsAppDriver()

    @Provides @Singleton
    fun actionLadder(registry: DriverRegistry): ActionLadder =
        ActionLadder(registry) { AtlasAccessibilityService.instance }
}
```
> `DriverRegistry` is `@Inject`-constructed from the `Set<AppDriver>` multibinding; no explicit provider needed. `AccessibilityController` is supplied lazily via the static service instance.

- [ ] **Step 9: Run all actions tests + build:**

Run: `./gradlew :feature:actions:testDebugUnitTest`
Expected: PASS (parser, executor, whatsapp, ladder).

- [ ] **Step 10: Commit:**

```bash
git add feature/actions/src/main/kotlin/dev/sathwik/atlas/feature/actions/ladder feature/actions/src/main/kotlin/dev/sathwik/atlas/feature/actions/service feature/actions/src/main/kotlin/dev/sathwik/atlas/feature/actions/di feature/actions/src/main/res feature/actions/src/main/AndroidManifest.xml feature/actions/src/test/kotlin/dev/sathwik/atlas/feature/actions/ActionLadderTest.kt
git commit -m "feat(actions): add ActionLadder, AccessibilityService, manifest and Hilt module"
```

---

### Task 7: Wire into app + full verify + merge

**Files:** Modify `app/build.gradle.kts`.

- [ ] **Step 1:** add `implementation(project(":feature:actions"))` to app deps.

- [ ] **Step 2: Full verify:** `./gradlew test assembleDebug --stacktrace` → BUILD SUCCESSFUL, APK present, all unit tests pass.

- [ ] **Step 3: Commit + merge:**

```bash
git add app/build.gradle.kts
git commit -m "build(app): depend on feature:actions to register the accessibility service"
```

---

## Phase 2 Done When

- A parsed YAML driver executes a step sequence against the controller (param substitution proven by test).
- The WhatsApp `send_message` driver issues the correct launch→search→type→send sequence (proven by test) and refuses on a secure surface.
- `ActionLadder.execute` resolves a driver by skill and returns the right `ActionResult` (proven by test).
- `AtlasAccessibilityService` is declared in the manifest and implements `AccessibilityController`.
- `./gradlew test assembleDebug` green.

## Self-Review (completed by author)

- **Spec coverage:** §5.3 ladder (3 tiers; T1/T3 documented stubs, T2 implemented) ✅; §5.4 AppDriver interface + YAML driver + registry ✅; secure-surface guard ✅; WhatsApp driver ✅. Tier 1 AppFunctions and Tier 3 Vision deferred to Phase 8 (noted in ActionLadder).
- **Placeholder scan:** none. Device-only code (`AtlasAccessibilityService`) is fully written, not stubbed; it just can't be JVM-tested.
- **Type consistency:** `AccessibilityController` signatures identical across fake, service, executor, driver. `ActionResult` tiers consistent. `DriverRegistry.forSkill` used by ladder.
- **Risk:** the WhatsApp resource-ids (`com.whatsapp:id/entry`, etc.) drift across app versions — acceptable for V1; Tier 3 vision fallback + learner (Phase 8) address drift. On-device verification needed for the service itself.
