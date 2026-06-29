package dev.sathwiky.zeruel.feature.reasoning.catalog

/** One action a skill supports, with its parameter names. */
data class ActionInfo(val name: String, val params: List<String>)

/** A skill (app) the planner may target, with its supported actions. */
data class SkillInfo(val skill: String, val displayName: String, val actions: List<ActionInfo>)
