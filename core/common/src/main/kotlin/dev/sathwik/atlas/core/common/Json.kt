package dev.sathwik.atlas.core.common

import kotlinx.serialization.json.Json

/**
 * Shared JSON instance. `encodeDefaults` on for stable, canonical output — important because the
 * trust ledger hashes serialized entry data, so the encoding must be deterministic.
 */
val AtlasJson: Json = Json {
    encodeDefaults = true
    explicitNulls = false
    ignoreUnknownKeys = true
    prettyPrint = false
}
