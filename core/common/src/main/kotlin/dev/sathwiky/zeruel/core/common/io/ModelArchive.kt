package dev.sathwiky.zeruel.core.common.io

import java.io.File
import java.io.InputStream
import java.util.zip.ZipInputStream

/** Extracts model zips into the app's files dir. Pure JVM so it is unit-tested without a device. */
object ModelArchive {

    /**
     * Extracts [zip] into [targetDir]. If every entry shares one top-level directory (e.g. the Vosk
     * model zip wraps everything in `vosk-model-small-en-us-0.15/`), that directory is stripped so
     * files land directly under [targetDir]. Rejects zip-slip entries that escape [targetDir].
     */
    fun unzipFlattened(zip: InputStream, targetDir: File) {
        val entries = mutableListOf<Pair<String, ByteArray?>>() // name → bytes (null = directory)
        ZipInputStream(zip).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                entries.add(entry.name to if (entry.isDirectory) null else zis.readBytes())
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val prefix = singleTopLevelDir(entries.map { it.first })
        targetDir.mkdirs()
        val root = targetDir.canonicalPath

        for ((name, bytes) in entries) {
            val rel = (if (prefix != null) name.removePrefix(prefix) else name).trim('/')
            if (rel.isEmpty()) continue
            val out = File(targetDir, rel)
            val outPath = out.canonicalPath
            if (outPath != root && !outPath.startsWith(root + File.separator)) {
                throw SecurityException("Blocked zip entry escaping target: $name")
            }
            if (bytes == null) {
                out.mkdirs()
            } else {
                out.parentFile?.mkdirs()
                out.writeBytes(bytes)
            }
        }
    }

    private fun singleTopLevelDir(names: List<String>): String? {
        val tops = names.filter { it.isNotBlank() }.map { it.substringBefore('/') }.toSet()
        if (tops.size != 1) return null
        val top = tops.first()
        val hasNested = names.any { it.startsWith("$top/") && it.length > top.length + 1 }
        return if (hasNested) "$top/" else null
    }
}
