package com.gymapp.core.data.sync

import android.content.Context
import androidx.room.withTransaction
import com.gymapp.core.data.db.GymDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Vincula los datos locales (que no guardan user_id) con la cuenta que sincroniza.
 *
 * - Primera sincronización con una cuenta (o cambio de anónimo a otra cuenta): todo lo local se
 *   encola para subirlo a esa cuenta y se reinician los cursores, así nada se queda solo en el móvil.
 * - Cerrar sesión: se borran los datos locales y la vinculación.
 * - Modo "solo en este móvil": el usuario prefirió no crear cuenta.
 */
class AccountBinding(
    context: Context,
    private val db: GymDatabase,
    private val outbox: RoomOutboxStore,
    /** Otros estados locales que se borran con los datos (p. ej. la descarga en curso). */
    private val onWipe: () -> Unit = {},
) {
    private val prefs = context.applicationContext.getSharedPreferences("gymapp_account", Context.MODE_PRIVATE)

    private val _localOnly = MutableStateFlow(prefs.getBoolean(KEY_LOCAL_ONLY, false))
    val localOnly: StateFlow<Boolean> = _localOnly.asStateFlow()

    private val _syncedOnce = MutableStateFlow(prefs.getBoolean(KEY_SYNCED, false))

    /** Ya hubo una sincronización completa con la cuenta actual (en un móvil nuevo: el perfil ya bajó). */
    val syncedOnce: StateFlow<Boolean> = _syncedOnce.asStateFlow()

    fun markSynced() {
        prefs.edit().putBoolean(KEY_SYNCED, true).apply()
        _syncedOnce.value = true
    }

    private val _syncMeasurements = MutableStateFlow(prefs.getBoolean(KEY_SYNC_MEASUREMENTS, false))

    /** Medidas corporales en la nube: desactivado por defecto (dato sensible, PLAN.md §2 punto 9). */
    val syncMeasurements: StateFlow<Boolean> = _syncMeasurements.asStateFlow()

    /** Al desactivarlo hay que borrar la copia del servidor; si no hay red, queda pendiente. */
    val measurementsPurgePending: Boolean get() = prefs.getBoolean(KEY_PURGE_MEASUREMENTS, false)

    suspend fun setSyncMeasurements(enabled: Boolean) {
        db.withTransaction {
            val sync = db.syncDao()
            sync.clearCursor(MEASUREMENTS)
            if (enabled) outbox.enqueue(MEASUREMENTS, db.measurementDao().allIds()) else sync.dropPending(MEASUREMENTS)
        }
        prefs.edit().putBoolean(KEY_SYNC_MEASUREMENTS, enabled).putBoolean(KEY_PURGE_MEASUREMENTS, !enabled).apply()
        _syncMeasurements.value = enabled
    }

    fun markMeasurementsPurged() {
        prefs.edit().putBoolean(KEY_PURGE_MEASUREMENTS, false).apply()
    }

    fun setLocalOnly(value: Boolean) {
        prefs.edit().putBoolean(KEY_LOCAL_ONLY, value).apply()
        _localOnly.value = value
    }

    /** Llamar antes de cada sincronización. */
    suspend fun bindTo(userId: String) {
        if (prefs.getString(KEY_USER, null) == userId) return
        val routines = db.routineDao()
        val workouts = db.workoutDao()
        db.withTransaction {
            db.profileDao().get()?.let { outbox.enqueue("profile", listOf(it.id)) }
            outbox.enqueue("routine", routines.allRoutineIds())
            outbox.enqueue("routine_day", routines.allDayIds())
            outbox.enqueue("routine_exercise", routines.allExerciseIds())
            outbox.enqueue("workout", workouts.allWorkoutIds())
            outbox.enqueue("workout_set", workouts.allSetIds())
            if (_syncMeasurements.value) outbox.enqueue(MEASUREMENTS, db.measurementDao().allIds())
            db.syncDao().clearCursors()
        }
        prefs.edit().putString(KEY_USER, userId).putBoolean(KEY_LOCAL_ONLY, false).putBoolean(KEY_SYNCED, false).apply()
        _localOnly.value = false
        _syncedOnce.value = false
    }

    suspend fun pendingChanges(): Int = db.syncDao().pendingCount()

    /** Borra todo lo local (al cerrar sesión). */
    suspend fun wipe() {
        withContext(Dispatchers.IO) { db.clearAllTables() }
        prefs.edit().clear().apply()
        _localOnly.value = false
        _syncedOnce.value = false
        _syncMeasurements.value = false
        onWipe()
    }

    companion object {
        const val MEASUREMENTS = "body_measurement"

        private const val KEY_USER = "bound_user_id"
        private const val KEY_SYNC_MEASUREMENTS = "sync_measurements"
        private const val KEY_PURGE_MEASUREMENTS = "purge_measurements"
        private const val KEY_LOCAL_ONLY = "local_only"
        private const val KEY_SYNCED = "synced_once"
    }
}
