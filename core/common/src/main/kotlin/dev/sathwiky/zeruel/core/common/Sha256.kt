package dev.sathwiky.zeruel.core.common

import java.security.MessageDigest

/** SHA-256 helpers used by the trust ledger's hash chain. Pure JVM, no Android deps. */
object Sha256 {
    fun hashHex(input: String): String = hashHex(input.toByteArray(Charsets.UTF_8))

    fun hashHex(bytes: ByteArray): String =
        MessageDigest.getInstance("SHA-256")
            .digest(bytes)
            .joinToString(separator = "") { byte -> "%02x".format(byte) }
}
