package dev.sathwiky.zeruel.core.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class Sha256Test {
    @Test fun `hashHex matches known NIST vector for abc`() {
        assertThat(Sha256.hashHex("abc"))
            .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
    }

    @Test fun `hashHex of empty string is the sha256 empty digest`() {
        assertThat(Sha256.hashHex(""))
            .isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
    }

    @Test fun `hashHex is deterministic`() {
        assertThat(Sha256.hashHex("zeruel")).isEqualTo(Sha256.hashHex("zeruel"))
    }
}
