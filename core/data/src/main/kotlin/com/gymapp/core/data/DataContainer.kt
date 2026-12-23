package com.gymapp.core.data

import com.gymapp.core.data.health.HealthConnectSource
import com.gymapp.core.data.training.TrainingCycle
import io.github.jan.supabase.functions.Functions
import com.gymapp.core.data.release.JsonManifestReleaseSource
import com.gymapp.core.data.release.SupabaseReleaseSource
import com.gymapp.core.updater.ReleaseSource
import android.content.Context
import com.gymapp.core.data.db.GymDatabase
import com.gymapp.core.data.repository.ProfileRepository
import com.gymapp.core.data.repository.RoutineRepository
import com.gymapp.core.data.repository.WorkoutRepository
import com.gymapp.core.data.auth.AuthRepository
import com.gymapp.core.data.sync.AccountBinding
import com.gymapp.core.data.sync.MappedSyncTable
import com.gymapp.core.data.sync.RoomOutboxStore
import com.gymapp.core.data.db.ProfileEntity
import com.gymapp.core.data.sync.ProfileMapper
import com.gymapp.core.data.sync.RoutineDayMapper
import com.gymapp.core.data.sync.RoutineExerciseMapper
import com.gymapp.core.data.sync.RoutineMapper
import com.gymapp.core.data.sync.SupabaseRemoteSource
import com.gymapp.core.data.sync.SyncEngine
import com.gymapp.core.data.sync.SyncTable
import com.gymapp.core.data.sync.SyncWorker
import com.gymapp.core.data.sync.WorkoutMapper
import com.gymapp.core.data.sync.WorkoutSetMapper
import com.gymapp.core.data.sync.BodyMeasurementMapper
import com.gymapp.core.data.sync.RemoteSource
import com.gymapp.core.data.repository.MeasurementRepository
import com.gymapp.core.data.transfer.DataTransfer
import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.auth
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import kotlinx.coroutines.flow.Flow

/** La Application de la app lo implementa; así el SyncWorker encuentra las dependencias. */
interface DataContainerOwner {
    val dataContainer: DataContainer
}

/**
 * Inyección manual (sin Hilt, para mantener el proyecto simple). Una instancia por proceso,
 * creada en la Application.
 */
class DataContainer(context: Context) {
    private val appContext = context.applicationContext

    val database: GymDatabase = GymDatabase.create(appContext)
    val outbox = RoomOutboxStore(database.syncDao())

    /** Cambios locales aún sin subir (0 = todo sincronizado). */
    val pendingChanges: Flow<Int> = database.syncDao().observePendingCount()

    /** null si no hay credenciales de Supabase en local.properties: la app funciona solo en local. */
    val supabase: SupabaseClient? =
        if (BuildConfig.SUPABASE_URL.isBlank() || BuildConfig.SUPABASE_ANON_KEY.isBlank()) {
            null
        } else {
            createSupabaseClient(BuildConfig.SUPABASE_URL, BuildConfig.SUPABASE_ANON_KEY) {
                install(Auth)
                install(Postgrest)
                install(Functions) // borrar la cuenta (Edge Function delete-account)
            }
        }

    // Antes de syncTables: la tabla de medidas consulta si su sincronización está activada
    /** Sueño, VFC y pulso en reposo de Health Connect para el Readiness Score (solo lectura). */
    val health = HealthConnectSource(appContext)

    /** Semana de descarga en curso (solo local). */
    val training = TrainingCycle(appContext)

    val account = AccountBinding(appContext, database, outbox, onWipe = training::clear)

    private val syncTables: List<SyncTable> = run {
        val m = database.measurementDao()
        val p = database.profileDao()
        val r = database.routineDao()
        val w = database.workoutDao()
        listOf(
            MappedSyncTable("profile", p::profiles, p::upsert, ProfileMapper::toJson, ProfileMapper::fromJson, ProfileEntity.LOCAL_ID) { it.id },
            MappedSyncTable("routine", r::routines, r::upsertRoutines, RoutineMapper::toJson, RoutineMapper::fromJson) { it.id },
            MappedSyncTable("routine_day", r::days, r::upsertDays, RoutineDayMapper::toJson, RoutineDayMapper::fromJson) { it.id },
            MappedSyncTable("routine_exercise", r::exercises, r::upsertExercises, RoutineExerciseMapper::toJson, RoutineExerciseMapper::fromJson) { it.id },
            MappedSyncTable("workout", w::workouts, w::upsertWorkouts, WorkoutMapper::toJson, WorkoutMapper::fromJson) { it.id },
            MappedSyncTable("workout_set", w::sets, w::upsertSets, WorkoutSetMapper::toJson, WorkoutSetMapper::fromJson) { it.id },
            MappedSyncTable(
                AccountBinding.MEASUREMENTS, m::byIds, m::upsert, BodyMeasurementMapper::toJson, BodyMeasurementMapper::fromJson,
                enabled = { account.syncMeasurements.value },
            ) { it.id },
        )
    }

    val remote: RemoteSource? = supabase?.let { SupabaseRemoteSource(it) }

    /**
     * De dónde lee el actualizador la última versión. En depuración solo el JSON de prueba:
     * un build de depuración no puede instalar encima un APK de release (firmas distintas).
     */
    val releaseSource: ReleaseSource? = when {
        BuildConfig.UPDATER_MANIFEST_URL.isNotBlank() -> JsonManifestReleaseSource(BuildConfig.UPDATER_MANIFEST_URL)
        BuildConfig.DEBUG -> null
        else -> supabase?.let { SupabaseReleaseSource(it) }
    }
    val syncEngine: SyncEngine? = remote?.let { SyncEngine(syncTables, outbox, it) }

    /** Usuario con sesión iniciada; espera a que Auth cargue la sesión guardada. */
    suspend fun currentUserId(): String? {
        val supabaseAuth = supabase?.auth ?: return null
        supabaseAuth.awaitInitialization()
        return supabaseAuth.currentUserOrNull()?.id
    }

    private val requestSync: () -> Unit = { SyncWorker.requestSoon(appContext) }

    // Tras iniciar sesión se sincroniza sin espera: en un móvil nuevo trae el perfil y evita repetir el onboarding
    val auth = AuthRepository(supabase, onSignedIn = { SyncWorker.requestSoon(appContext, delaySeconds = 0) }, wipeLocalData = account::wipe)

    val profile = ProfileRepository(database, outbox, requestSync)
    val routines = RoutineRepository(database, outbox, requestSync)
    val workouts = WorkoutRepository(database, outbox, requestSync)
    val measurements = MeasurementRepository(database, outbox, syncEnabled = { account.syncMeasurements.value }, requestSync)
    val dataTransfer = DataTransfer(database, outbox, requestSync, measurements)

    /** Activa o desactiva subir las medidas corporales; al desactivarlo se borran del servidor. */
    suspend fun setMeasurementSync(enabled: Boolean) {
        account.setSyncMeasurements(enabled)
        SyncWorker.requestSoon(appContext, delaySeconds = 0)
    }

    fun start() {
        if (syncEngine != null) SyncWorker.schedulePeriodic(appContext)
    }
}
