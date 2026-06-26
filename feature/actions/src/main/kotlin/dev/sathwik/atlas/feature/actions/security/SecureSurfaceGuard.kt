package dev.sathwik.atlas.feature.actions.security

import dev.sathwik.atlas.feature.actions.control.AccessibilityController

/** Single chokepoint deciding whether automation must stop for in-person human confirmation. */
object SecureSurfaceGuard {
    suspend fun mustStop(controller: AccessibilityController): Boolean = controller.isSecureSurface()
}
