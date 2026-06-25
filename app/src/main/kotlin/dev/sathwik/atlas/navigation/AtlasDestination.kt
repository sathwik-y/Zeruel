package dev.sathwik.atlas.navigation

/** Top-level navigation destinations. Phase 0 ships only Home; later phases add the rest. */
enum class AtlasDestination(val route: String, val label: String) {
    HOME("home", "Home"),
}
