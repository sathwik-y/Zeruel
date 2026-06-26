package dev.sathwik.atlas.core.model

/** A recorded, replayable sequence of action steps, captured by the macro recorder. */
data class Macro(val name: String, val plan: Plan)
