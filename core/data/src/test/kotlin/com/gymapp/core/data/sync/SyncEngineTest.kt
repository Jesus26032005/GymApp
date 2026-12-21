package com.gymapp.core.data.sync

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

/** Fila mínima para probar el motor sin Room ni red. */
private data class Row(val id: String, val value: String, val updatedAt: String = "")

private class FakeTable(override val name: String) : SyncTable {
    val rows = linkedMapOf<String, Row>()
    var enabled = true
    override fun isEnabled() = enabled
    override suspend fun loadForPush(ids: List<String>, userId: String) = ids.mapNotNull { rows[it] }.map {
        buildJsonObject { put("id", it.id); put("user_id", userId); put("value", it.value) }
    }
    override suspend fun applyPulled(rows: List<JsonObject>, skipIds: Set<String>) {
        rows.filter { it.s("id") !in skipIds }.forEach { this.rows[it.s("id")] = Row(it.s("id"), it.s("value"), it.s("updated_at")) }
    }
}

private class FakeOutbox : OutboxStore {
    var seq = 0L
    val items = mutableListOf<OutboxItem>()
    val cursors = mutableMapOf<String, SyncCursor>()
    fun enqueue(table: String, id: String) {
        items.removeAll { it.table == table && it.rowId == id }
        items += OutboxItem(++seq, table, id)
    }
    override suspend fun pending(table: String, limit: Int) = items.filter { it.table == table }.sortedBy { it.seq }.take(limit)
    override suspend fun pendingIds(table: String, ids: List<String>) = items.filter { it.table == table && it.rowId in ids }.map { it.rowId }.toSet()
    override suspend fun remove(seqs: List<Long>) { items.removeAll { it.seq in seqs } }
    override suspend fun cursor(table: String) = cursors[table]
    override suspend fun saveCursor(table: String, cursor: SyncCursor) { cursors[table] = cursor }
}

/** Servidor en memoria: asigna updated_at creciente como el trigger de Postgres. */
private class FakeRemote : RemoteSource {
    var clock = 0
    val tables = mutableMapOf<String, MutableMap<String, JsonObject>>()
    val upsertOrder = mutableListOf<String>()
    var failUpserts = false
    fun serverWrite(table: String, id: String, value: String, user: String = "u1") {
        val t = tables.getOrPut(table) { linkedMapOf() }
        t[id] = buildJsonObject { put("id", id); put("user_id", user); put("value", value); put("updated_at", stamp()) }
    }
    private fun stamp() = "2026-12-17T10:00:%02d+00:00".format(++clock)
    override suspend fun upsert(table: String, rows: List<JsonObject>) {
        if (failUpserts) error("sin red")
        upsertOrder += table
        rows.forEach { r -> serverWrite(table, r.s("id"), r.s("value"), r.s("user_id")) }
    }
    override suspend fun pullAfter(table: String, userId: String, after: SyncCursor?, limit: Int) =
        tables[table].orEmpty().values
            .filter { it.s("user_id") == userId }
            .sortedWith(compareBy({ it.s("updated_at") }, { it.s("id") }))
            .filter { after == null || it.s("updated_at") > after.updatedAt || (it.s("updated_at") == after.updatedAt && it.s("id") > after.lastId) }
            .take(limit)
    override suspend fun deleteAll(table: String, userId: String) {
        tables[table]?.values?.removeAll { it.s("user_id") == userId }
    }
}

private fun JsonObject.s(key: String) = (this[key] as JsonPrimitive).jsonPrimitive.content

class SyncEngineTest {
    private val parent = FakeTable("routine")
    private val child = FakeTable("routine_day")
    private val outbox = FakeOutbox()
    private val remote = FakeRemote()
    private fun engine(pageSize: Int = 500) = SyncEngine(listOf(parent, child), outbox, remote, pageSize)

    @Test
    fun disabledTablesAreNeitherPushedNorPulled() = runTest {
        child.enabled = false
        child.rows["d1"] = Row("d1", "medida privada"); outbox.enqueue("routine_day", "d1")
        remote.serverWrite("routine_day", "d2", "en el servidor")

        val report = engine().sync("u1")

        assertEquals(0, report.pushed + report.pulled)
        assertEquals(1, outbox.items.size) // sigue en cola; quien desactiva la tabla decide qué hacer con ella
        assertTrue("d2" !in child.rows)
    }

    @Test
    fun pushesPendingRowsParentsFirstAndClearsTheQueue() = runTest {
        child.rows["d1"] = Row("d1", "día"); outbox.enqueue("routine_day", "d1")
        parent.rows["r1"] = Row("r1", "rutina"); outbox.enqueue("routine", "r1")

        val pushed = engine().push("u1")

        assertEquals(2, pushed)
        assertEquals(listOf("routine", "routine_day"), remote.upsertOrder)
        assertTrue(outbox.items.isEmpty())
        assertEquals("u1", remote.tables.getValue("routine").getValue("r1").s("user_id"))
    }

    @Test
    fun failedUploadKeepsTheQueue() = runTest {
        parent.rows["r1"] = Row("r1", "rutina"); outbox.enqueue("routine", "r1")
        remote.failUpserts = true
        assertFailsWith<IllegalStateException> { engine().push("u1") }
        assertEquals(1, outbox.items.size)
    }

    @Test
    fun pullsOnlyMyRowsAndAdvancesTheCursor() = runTest {
        remote.serverWrite("routine", "r1", "mía")
        remote.serverWrite("routine", "r2", "ajena", user = "u2")

        assertEquals(1, engine().pull("u1"))
        assertEquals(setOf("r1"), parent.rows.keys)

        // Segunda pasada: nada nuevo
        assertEquals(0, engine().pull("u1"))
        remote.serverWrite("routine", "r1", "editada en otro móvil")
        assertEquals(1, engine().pull("u1"))
        assertEquals("editada en otro móvil", parent.rows.getValue("r1").value)
    }

    @Test
    fun unsyncedLocalChangesWinOverServerChanges() = runTest {
        remote.serverWrite("routine", "r1", "servidor")
        parent.rows["r1"] = Row("r1", "local sin subir"); outbox.enqueue("routine", "r1")

        engine().pull("u1")
        assertEquals("local sin subir", parent.rows.getValue("r1").value)

        engine().sync("u1") // sube y vuelve a bajar: el servidor ya tiene la versión local
        assertEquals("local sin subir", remote.tables.getValue("routine").getValue("r1").s("value"))
        assertEquals("local sin subir", parent.rows.getValue("r1").value)
    }

    @Test
    fun pagesThroughLargeTablesWithoutSkippingRows() = runTest {
        repeat(23) { remote.serverWrite("routine", "r%02d".format(it), "v$it") }
        assertEquals(23, engine(pageSize = 5).pull("u1"))
        assertEquals(23, parent.rows.size)
    }

    @Test
    fun pagesThroughALargeOutbox() = runTest {
        repeat(12) { parent.rows["r$it"] = Row("r$it", "v"); outbox.enqueue("routine", "r$it") }
        assertEquals(12, engine(pageSize = 5).push("u1"))
        assertTrue(outbox.items.isEmpty())
    }

    @Test
    fun rowsDeletedLocallyBeforeUploadAreSkipped() = runTest {
        outbox.enqueue("routine", "fantasma")
        assertEquals(0, engine().push("u1"))
        assertTrue(outbox.items.isEmpty())
    }
}
