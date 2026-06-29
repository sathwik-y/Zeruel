package dev.sathwiky.zeruel.feature.assistant

import android.net.Uri

/**
 * First-run on-device model setup, surfaced in Settings. The Vosk voice model (~50 MB) and the
 * MiniLM memory model (~23 MB) are imported from user-supplied zips via the system file picker —
 * nothing is downloaded. Implemented in :app over the voice/memory providers.
 */
interface ModelProvisioning {
    fun voiceInstalled(): Boolean
    fun memoryInstalled(): Boolean

    /** Import a picked zip into the voice (Vosk) model dir. Returns true on success. */
    suspend fun importVoice(uri: Uri): Boolean

    /** Import a picked zip into the memory (MiniLM) model dir. Returns true on success. */
    suspend fun importMemory(uri: Uri): Boolean

    /** Re-index memory sources (e.g. after a model import); returns rows stored. */
    suspend fun reindexMemory(): Int
}
