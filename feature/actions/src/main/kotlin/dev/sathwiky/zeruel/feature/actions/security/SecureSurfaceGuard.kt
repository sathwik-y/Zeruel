package dev.sathwiky.zeruel.feature.actions.security

import dev.sathwiky.zeruel.feature.actions.control.AccessibilityController

/** Single chokepoint deciding whether automation must stop for in-person human confirmation. */
object SecureSurfaceGuard {
    suspend fun mustStop(controller: AccessibilityController): Boolean = controller.isSecureSurface()
}
