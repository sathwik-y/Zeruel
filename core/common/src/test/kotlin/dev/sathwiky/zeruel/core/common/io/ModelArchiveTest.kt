package dev.sathwiky.zeruel.core.common.io

import com.google.common.truth.Truth.assertThat
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ModelArchiveTest {

    private fun zipOf(vararg entries: Pair<String, String>): ByteArray {
        val bos = ByteArrayOutputStream()
        ZipOutputStream(bos).use { zos ->
            for ((name, content) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray())
                zos.closeEntry()
            }
        }
        return bos.toByteArray()
    }

    private fun tempDir(): File =
        File.createTempFile("zeruel-model", "").apply { delete(); mkdirs() }

    @Test fun `strips a single top-level directory`() {
        val zip = zipOf("minilm/model.onnx" to "M", "minilm/vocab.txt" to "V")
        val target = tempDir()
        ModelArchive.unzipFlattened(ByteArrayInputStream(zip), target)
        assertThat(File(target, "model.onnx").readText()).isEqualTo("M")
        assertThat(File(target, "vocab.txt").readText()).isEqualTo("V")
        assertThat(File(target, "minilm").exists()).isFalse()
    }

    @Test fun `keeps structure when there is no single top-level directory`() {
        val zip = zipOf("am/final.mdl" to "A", "conf/model.conf" to "C")
        val target = tempDir()
        ModelArchive.unzipFlattened(ByteArrayInputStream(zip), target)
        assertThat(File(target, "am/final.mdl").readText()).isEqualTo("A")
        assertThat(File(target, "conf/model.conf").readText()).isEqualTo("C")
    }

    @Test fun `rejects entries that escape the target directory`() {
        val zip = zipOf("keep.txt" to "ok", "../escape.txt" to "evil")
        val target = tempDir()
        var threw = false
        try {
            ModelArchive.unzipFlattened(ByteArrayInputStream(zip), target)
        } catch (e: SecurityException) {
            threw = true
        }
        assertThat(threw).isTrue()
    }
}
