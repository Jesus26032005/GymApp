package com.gymapp.core.data.sync

import com.gymapp.core.data.db.OutboxEntity
import com.gymapp.core.data.db.SyncCursorEntity
import com.gymapp.core.data.db.SyncDao

class RoomOutboxStore(private val dao: SyncDao) : OutboxStore {
    override suspend fun pending(table: String, limit: Int) =
        dao.pending(table, limit).map { OutboxItem(it.seq, it.tableName, it.rowId) }

    // SQLite admite un número limitado de parámetros: se consulta en bloques
    override suspend fun pendingIds(table: String, ids: List<String>): Set<String> =
        ids.chunked(500).flatMap { dao.pendingIds(table, it) }.toSet()

    override suspend fun remove(seqs: List<Long>) = seqs.chunked(500).forEach { dao.remove(it) }

    override suspend fun cursor(table: String) = dao.cursor(table)?.let { SyncCursor(it.updatedAt, it.lastId) }

    override suspend fun saveCursor(table: String, cursor: SyncCursor) =
        dao.saveCursor(SyncCursorEntity(table, cursor.updatedAt, cursor.lastId))

    /** Encola cambios locales. Llamar dentro de la misma transacción que la escritura. */
    suspend fun enqueue(table: String, ids: List<String>, now: Long = System.currentTimeMillis()) {
        if (ids.isNotEmpty()) dao.enqueue(ids.map { OutboxEntity(tableName = table, rowId = it, enqueuedAt = now) })
    }
}
