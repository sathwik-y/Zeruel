package dev.sathwiky.zeruel.core.data

import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

/**
 * Real Room migrations. Adding these means a schema change upgrades an existing install in place
 * instead of falling back to a destructive rebuild that would wipe the trust ledger, memory index,
 * trust levels, and MCP clients.
 */

/** v2 → v3: record each memory item's own timestamp (SMS sent/received date), not just index time. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE memory_entries ADD COLUMN sourceTimestamp INTEGER NOT NULL DEFAULT 0")
    }
}

/** Every migration, in order, wired into the database builder. */
val ZERUEL_MIGRATIONS = arrayOf(MIGRATION_2_3)
