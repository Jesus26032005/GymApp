package com.gymapp.core.data.sync

import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Posición de descarga: última fila vista, ordenando por (updated_at, id). */
data class SyncCursor(val updatedAt: String, val lastId: String)

data class OutboxItem(val seq: Long, val table: String, val rowId: String)

/** Cola de cambios locales pendientes. */
interface OutboxStore {
    suspend fun pending(table: String, limit: Int): List<OutboxItem>
    suspend fun pendingIds(table: String, ids: List<String>): Set<String>
    suspend fun remove(seqs: List<Long>)
    suspend fun cursor(table: String): SyncCursor?
    suspend fun saveCursor(table: String, cursor: SyncCursor)
}

/** Una tabla sincronizable: sabe leer sus filas locales como JSON y aplicar las del servidor. */
interface SyncTable {
    val name: String
    /** Filas locales listas para subir (con user_id). Las que ya no existan se omiten. */
    suspend fun loadForPush(ids: List<String>, userId: String): List<JsonObject>
    /** Guarda filas descargadas, salvo las de [skipIds] (tienen cambios locales sin subir). */
    suspend fun applyPulled(rows: List<JsonObject>, skipIds: Set<String>)

    /** Si es false se salta (p. ej. medidas corporales mientras el usuario no active su sincronización). */
    fun isEnabled(): Boolean = true

    /** Id local de una fila del servidor (casi siempre la misma; el perfil usa una id local fija). */
    fun localId(row: JsonObject): String = requireNotNull(row["id"]).jsonPrimitive.content
}

/** Servidor (Supabase/PostgREST). */
interface RemoteSource {
    suspend fun upsert(table: String, rows: List<JsonObject>)
    /** Filas del usuario con (updated_at, id) > [after], en orden ascendente. */
    suspend fun pullAfter(table: String, userId: String, after: SyncCursor?, limit: Int): List<JsonObject>
    /** Borra de verdad todas las filas del usuario en [table] (al dejar de sincronizar datos sensibles). */
    suspend fun deleteAll(table: String, userId: String)
}

data class SyncReport(val pushed: Int, val pulled: Int)

/**
 * Sincronización offline-first (PLAN.md §6.3). Room es la fuente de verdad en el móvil:
 *  1. **Subida**: lo encolado en el outbox se sube con upsert, en orden de dependencias
 *     (padres antes que hijos). Solo se quita de la cola lo que se leyó antes de subir.
 *  2. **Descarga**: por tabla, lo cambiado en el servidor desde el último cursor, por páginas.
 *
 * Conflictos: gana el cambio más reciente en llegar al servidor (updated_at lo fija Postgres),
 * con una excepción: una fila con cambios locales aún sin subir no se sobrescribe; ese cambio
 * se subirá en la siguiente pasada y será el más reciente. Los borrados son lógicos (deleted_at).
 */
class SyncEngine(
    /** En orden de dependencias: routine → routine_day → routine_exercise → workout → workout_set. */
    private val tables: List<SyncTable>,
    private val outbox: OutboxStore,
    private val remote: RemoteSource,
    private val pageSize: Int = 500,
) {
    init {
        require(pageSize > 0)
        require(tables.map { it.name }.toSet().size == tables.size) { "Tablas repetidas" }
    }

    suspend fun sync(userId: String): SyncReport {
        val pushed = push(userId)
        val pulled = pull(userId)
        return SyncReport(pushed, pulled)
    }

    suspend fun push(userId: String): Int {
        var total = 0
        for (table in tables.filter { it.isEnabled() }) {
            while (true) {
                val batch = outbox.pending(table.name, pageSize)
                if (batch.isEmpty()) break
                val rows = table.loadForPush(batch.map { it.rowId }, userId)
                remote.upsert(table.name, rows) // si falla, la cola queda intacta y se reintenta
                outbox.remove(batch.map { it.seq })
                total += rows.size
                if (batch.size < pageSize) break
            }
        }
        return total
    }

    suspend fun pull(userId: String): Int {
        var total = 0
        for (table in tables.filter { it.isEnabled() }) {
            var cursor = outbox.cursor(table.name)
            while (true) {
                val rows = remote.pullAfter(table.name, userId, cursor, pageSize)
                if (rows.isEmpty()) break
                val ids = rows.map { table.localId(it) }
                table.applyPulled(rows, outbox.pendingIds(table.name, ids))
                val last = rows.last()
                cursor = SyncCursor(last.string("updated_at"), last.string("id"))
                outbox.saveCursor(table.name, cursor)
                total += rows.size
                if (rows.size < pageSize) break
            }
        }
        return total
    }

    private fun JsonObject.string(key: String): String =
        requireNotNull(this[key]) { "Falta $key en la respuesta del servidor" }.jsonPrimitive.content
}
