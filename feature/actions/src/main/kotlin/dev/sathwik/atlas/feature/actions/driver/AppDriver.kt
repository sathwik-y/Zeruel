package dev.sathwik.atlas.feature.actions.driver

import dev.sathwik.atlas.core.model.ActionResult
import dev.sathwik.atlas.feature.actions.control.AccessibilityController

data class ActionDescriptor(val name: String, val params: List<String>)

/**
 * A pluggable per-app driver. [skill] (lowercase) is how the planner addresses it; [packageName]
 * is the Android package it drives.
 */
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
