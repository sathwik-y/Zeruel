package dev.sathwiky.zeruel.core.common

/** Marker for the first entry's previous-hash slot. */
const val GENESIS_HASH: String = "GENESIS"

/** Tamper-evident chaining for the trust ledger. */
object LedgerHashing {
    /**
     * Hash of one ledger entry. Binds the canonical entry data to the previous entry's hash,
     * so any retroactive edit to an earlier entry breaks every subsequent hash.
     */
    fun entryHash(canonicalData: String, prevHash: String): String =
        Sha256.hashHex("$prevHash\n$canonicalData")
}
