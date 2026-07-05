package dev.sathwiky.zeruel.feature.memory.sms

import android.content.Context
import android.database.Cursor
import android.net.Uri
import dev.sathwiky.zeruel.core.model.MemorySource
import dev.sathwiky.zeruel.feature.memory.MemorySourceReader
import dev.sathwiky.zeruel.feature.memory.RawRecord
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Reads SMS inbox/sent via ContentResolver. Returns empty when READ_SMS is not granted. */
class SmsReader(private val context: Context) : MemorySourceReader {

    override val source: MemorySource = MemorySource.SMS

    override suspend fun read(sinceMillis: Long): List<RawRecord> = withContext(Dispatchers.IO) {
        val uri = Uri.parse("content://sms")
        val projection = arrayOf("_id", "address", "body", "date", "type")
        val out = ArrayList<RawRecord>()
        val cursor: Cursor = runCatching {
            // Oldest-first so incremental indexing's watermark (max stored date) advances contiguously
            // and an interrupted first index resumes from where it stopped.
            context.contentResolver.query(
                uri, projection, "date > ?", arrayOf(sinceMillis.toString()), "date ASC",
            )
        }.getOrNull() ?: return@withContext emptyList()
        cursor.use { c ->
            val idCol = c.getColumnIndex("_id")
            val addrCol = c.getColumnIndex("address")
            val bodyCol = c.getColumnIndex("body")
            val dateCol = c.getColumnIndex("date")
            val typeCol = c.getColumnIndex("type")
            while (c.moveToNext()) {
                val body = if (bodyCol >= 0) c.getString(bodyCol).orEmpty() else ""
                if (body.isBlank()) continue
                val address = if (addrCol >= 0) c.getString(addrCol).orEmpty() else ""
                val date = if (dateCol >= 0) c.getLong(dateCol) else 0L
                val type = if (typeCol >= 0) c.getInt(typeCol) else 0
                out.add(
                    RawRecord(
                        source = MemorySource.SMS,
                        externalId = if (idCol >= 0) c.getString(idCol).orEmpty() else body.hashCode().toString(),
                        subject = address,
                        content = body,
                        timestampMillis = date,
                        metadata = mapOf("type" to if (type == 2) "sent" else "inbox"),
                    ),
                )
            }
        }
        out
    }
}
