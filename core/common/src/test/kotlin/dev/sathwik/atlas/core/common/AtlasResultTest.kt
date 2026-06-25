package dev.sathwik.atlas.core.common

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class AtlasResultTest {
    @Test fun `map transforms success value`() {
        val r = AtlasResult.Success(2).map { it * 3 }
        assertThat((r as AtlasResult.Success).value).isEqualTo(6)
    }

    @Test fun `map leaves failure untouched`() {
        val r: AtlasResult<Int> = AtlasResult.Failure("boom")
        assertThat(r.map { it * 3 }).isInstanceOf(AtlasResult.Failure::class.java)
    }

    @Test fun `fold picks the right branch`() {
        val ok = AtlasResult.Success("x").fold(onSuccess = { "S:$it" }, onFailure = { "F:$it" })
        val no: String = AtlasResult.Failure("e").fold(onSuccess = { "S:$it" }, onFailure = { "F:$it" })
        assertThat(ok).isEqualTo("S:x")
        assertThat(no).isEqualTo("F:e")
    }

    @Test fun `getOrNull returns value or null`() {
        assertThat(AtlasResult.Success(5).getOrNull()).isEqualTo(5)
        assertThat((AtlasResult.Failure("e") as AtlasResult<Int>).getOrNull()).isNull()
    }
}
