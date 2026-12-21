package com.gymapp.core.data.repository

import androidx.room.withTransaction
import com.gymapp.core.data.db.BodyMeasurementEntity
import com.gymapp.core.data.db.GymDatabase
import com.gymapp.core.data.sync.AccountBinding
import com.gymapp.core.data.sync.RoomOutboxStore
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.util.UUID

/** Valores de una medición tal como los introduce el usuario (siempre en kg y cm). */
data class MeasurementInput(
    val date: LocalDate,
    val weightKg: Double? = null,
    val bodyFatPct: Double? = null,
    val waistCm: Double? = null,
    val hipCm: Double? = null,
    val chestCm: Double? = null,
    val armCm: Double? = null,
    val thighCm: Double? = null,
) {
    val isEmpty: Boolean get() = listOf(weightKg, bodyFatPct, waistCm, hipCm, chestCm, armCm, thighCm).all { it == null }

    /** Rangos amplios solo para cazar errores de tecleo (p. ej. 750 kg); no son valores "normales". */
    fun errors(): List<String> = buildList {
        if (weightKg != null && weightKg !in 20.0..400.0) add("El peso debe estar entre 20 y 400 kg")
        if (bodyFatPct != null && bodyFatPct !in 2.0..75.0) add("El % de grasa debe estar entre 2 y 75")
        listOf("Cintura" to waistCm, "Cadera" to hipCm, "Pecho" to chestCm, "Brazo" to armCm, "Muslo" to thighCm).forEach { (name, v) ->
            if (v != null && v !in 10.0..300.0) add("$name: entre 10 y 300 cm")
        }
        if (date.isAfter(LocalDate.now().plusDays(1))) add("La fecha no puede ser futura")
    }
}

/**
 * Medidas corporales. Se guardan solo en el móvil; se encolan para subir únicamente si el usuario
 * activó su sincronización ([syncEnabled]).
 */
class MeasurementRepository(
    private val db: GymDatabase,
    private val outbox: RoomOutboxStore,
    private val syncEnabled: () -> Boolean,
    private val requestSync: () -> Unit,
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val dao = db.measurementDao()

    fun observeAll(): Flow<List<BodyMeasurementEntity>> = dao.observeAll()

    suspend fun all(): List<BodyMeasurementEntity> = dao.all()

    /** Crea una medición, o la sustituye si se pasa [id]. */
    suspend fun save(input: MeasurementInput, id: String? = null): String {
        require(!input.isEmpty && input.errors().isEmpty())
        val now = clock()
        val row = BodyMeasurementEntity(
            id = id ?: UUID.randomUUID().toString(), measuredOn = input.date.toString(),
            weightKg = input.weightKg, bodyFatPct = input.bodyFatPct, waistCm = input.waistCm,
            hipCm = input.hipCm, chestCm = input.chestCm, armCm = input.armCm, thighCm = input.thighCm,
            updatedAt = now,
        )
        write(listOf(row), now)
        return row.id
    }

    suspend fun delete(id: String) {
        val now = clock()
        val row = dao.get(id) ?: return
        write(listOf(row.copy(deletedAt = now, updatedAt = now)), now)
    }

    /** Importación: filas ya construidas (ids deterministas para que reimportar no duplique). */
    suspend fun upsertAll(rows: List<BodyMeasurementEntity>) {
        if (rows.isNotEmpty()) write(rows, clock())
    }

    private suspend fun write(rows: List<BodyMeasurementEntity>, now: Long) {
        val sync = syncEnabled()
        db.withTransaction {
            dao.upsert(rows)
            if (sync) outbox.enqueue(AccountBinding.MEASUREMENTS, rows.map { it.id }, now)
        }
        if (sync) requestSync()
    }
}
