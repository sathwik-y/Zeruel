package dev.sathwiky.zeruel.feature.actions.driver

import javax.inject.Inject
import javax.inject.Singleton

/** Holds all available drivers, keyed by skill name and package. Populated via Hilt multibinding. */
@Singleton
class DriverRegistry @Inject constructor(drivers: Set<@JvmSuppressWildcards AppDriver>) {
    private val bySkill = drivers.associateBy { it.skill.lowercase() }
    private val byPackage = drivers.associateBy { it.packageName }

    fun forSkill(skill: String): AppDriver? = bySkill[skill.lowercase()]
    fun forPackage(pkg: String): AppDriver? = byPackage[pkg]
    fun all(): List<AppDriver> = bySkill.values.toList()
}
