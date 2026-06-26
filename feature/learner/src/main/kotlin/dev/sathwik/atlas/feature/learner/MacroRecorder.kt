package dev.sathwik.atlas.feature.learner

import dev.sathwik.atlas.core.model.ActionStep
import dev.sathwik.atlas.core.model.Macro
import dev.sathwik.atlas.core.model.Plan

/** Captures a sequence of action steps and compiles them into a replayable Macro (a Plan). */
class MacroRecorder {
    private val steps = mutableListOf<ActionStep>()
    var isRecording: Boolean = false
        private set

    fun start() {
        steps.clear()
        isRecording = true
    }

    fun record(step: ActionStep) {
        if (isRecording) steps.add(step)
    }

    fun cancel() {
        isRecording = false
        steps.clear()
    }

    /** Stops recording; returns the Macro, or null if nothing was captured. */
    fun stop(name: String): Macro? {
        if (!isRecording || steps.isEmpty()) {
            isRecording = false
            steps.clear()
            return null
        }
        val macro = Macro(name, Plan(intent = name, steps = steps.toList()))
        isRecording = false
        steps.clear()
        return macro
    }
}
