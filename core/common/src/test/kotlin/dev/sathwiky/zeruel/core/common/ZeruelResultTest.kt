package dev.sathwiky.zeruel.core.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class ZeruelResultTest {
    @Test fun `map transforms success value`() {
        val r = ZeruelResult.Success(2).map { it * 3 }
        assertThat((r as ZeruelResult.Success).value).isEqualTo(6)
    }

    @Test fun `map leaves failure untouched`() {
        val r: ZeruelResult<Int> = ZeruelResult.Failure("boom")
        assertThat(r.map { it * 3 }).isInstanceOf(ZeruelResult.Failure::class.java)
    }

    @Test fun `fold picks the right branch`() {
        val ok = ZeruelResult.Success("x").fold(onSuccess = { "S:$it" }, onFailure = { "F:$it" })
        val no: String = ZeruelResult.Failure("e").fold(onSuccess = { "S:$it" }, onFailure = { "F:$it" })
        assertThat(ok).isEqualTo("S:x")
        assertThat(no).isEqualTo("F:e")
    }

    @Test fun `getOrNull returns value or null`() {
        assertThat(ZeruelResult.Success(5).getOrNull()).isEqualTo(5)
        assertThat((ZeruelResult.Failure("e") as ZeruelResult<Int>).getOrNull()).isNull()
    }
}
