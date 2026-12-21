package com.gymapp.core.data.sync

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.postgrest.from
import io.github.jan.supabase.postgrest.query.Order
import kotlinx.serialization.json.JsonObject

class SupabaseRemoteSource(private val client: SupabaseClient) : RemoteSource {

    /** El perfil se identifica por id = auth.uid(); el resto de tablas, por user_id. */
    private fun ownerColumn(table: String) = if (table == "profile") "id" else "user_id"

    override suspend fun upsert(table: String, rows: List<JsonObject>) {
        if (rows.isEmpty()) return
        client.from(table).upsert(rows) // on conflict (id) do update
    }

    override suspend fun deleteAll(table: String, userId: String) {
        client.from(table).delete { filter { eq(ownerColumn(table), userId) } }
    }

    override suspend fun pullAfter(table: String, userId: String, after: SyncCursor?, limit: Int): List<JsonObject> =
        client.from(table).select {
            filter {
                // RLS también deja leer rutinas de grupo y entrenos compartidos con un coach: aquí solo los míos
                eq(ownerColumn(table), userId)
                if (after != null) {
                    or {
                        gt("updated_at", after.updatedAt)
                        and {
                            eq("updated_at", after.updatedAt)
                            gt("id", after.lastId)
                        }
                    }
                }
            }
            order("updated_at", Order.ASCENDING)
            order("id", Order.ASCENDING)
            limit(limit.toLong())
        }.decodeList<JsonObject>()
}
